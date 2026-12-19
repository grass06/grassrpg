package dev.minigame.rpg.plugin;

import dev.minigame.rpg.combat.DummyManager;
import dev.minigame.rpg.dialogue.ChatClient;
import dev.minigame.rpg.dialogue.DialogueConfig;
import dev.minigame.rpg.dialogue.DialogueService;
import dev.minigame.rpg.dialogue.GroqChatClient;
import dev.minigame.rpg.dialogue.LocalDialogueParser;
import dev.minigame.rpg.dialogue.NpcPersona;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.life.NpcIdentity;
import dev.minigame.rpg.life.PersonaFactory;
import dev.minigame.rpg.life.Routines;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.reputation.ReputationService;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.npc.NpcManager;
import dev.minigame.rpg.profile.ProfileRepository;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.persistence.SqliteProfileRepository;
import dev.minigame.rpg.persistence.SqliteWorldStore;
import dev.minigame.rpg.skill.StandardXpCurve;
import dev.minigame.rpg.skill.XpCurve;
import dev.minigame.rpg.title.TitleService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Core plugin: owns the profile store and service, wires them to Bukkit's lifecycle (load on join,
 * save-and-evict on quit, periodic autosave), and registers the {@code /rpg} command. Future RPG
 * feature plugins depend on this one and reach the services through {@link #profiles()}.
 */
public final class RpgCorePlugin extends JavaPlugin implements Listener {

    private static final long AUTOSAVE_TICKS = 20L * 60L * 5L; // every 5 minutes

    private static final long ANIMATION_TICKS = 1L; // NPC walking and gaze run every tick

    private final XpCurve xpCurve = new StandardXpCurve();
    private ProfileRepository repository;
    private ProfileService profiles;
    private NpcManager npcs;
    private DummyManager dummies;
    private TitleService titles;
    private ClaimMap claims;
    private KingdomService kingdoms;
    private WarService wars;
    private ConversationManager conversations;
    private ReputationService reputation;
    private SqliteWorldStore worldStore;
    private PlayerShops playerShops;
    private boolean shopsLoaded;
    /** The shared market every merchant trades against. */
    private final dev.minigame.rpg.economy.Market market = dev.minigame.rpg.economy.Goods.newMarket();
    private BukkitTask marketTask;
    private dev.minigame.rpg.gui.Shops shops;
    private BukkitTask conversationTimeoutTask;
    private final dev.minigame.rpg.guild.GuildService guilds = new dev.minigame.rpg.guild.GuildService();
    private final dev.minigame.rpg.kingdom.SpawnZone spawnZone = new dev.minigame.rpg.kingdom.SpawnZone();
    private GuildCommand guildCommand;

    /** The faction id ordinary village NPCs regard the player by, until they belong to a kingdom. */
    private static final String VILLAGE_FACTION = "village";
    private dev.minigame.rpg.monster.Monsters monsters;
    private Festival festival;
    private dev.minigame.rpg.monster.Lairs lairs;
    private dev.minigame.rpg.carriage.Carriages carriages;
    private CrownLedger ledger;
    private CrownWars crownWars;
    private Scars scars;
    private QuestDesk quests;
    private boolean lairsLoaded;
    private BukkitTask autosaveTask;
    private BukkitTask animationTask;
    private BukkitTask dummyTask;
    private BukkitTask routineTask;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Could not create the data folder; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Path db = getDataFolder().toPath().resolve("rpg.db");
        try {
            repository = new SqliteProfileRepository(db);
        } catch (RuntimeException e) {
            getLogger().severe("Could not open the profile database: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        profiles = new ProfileService(repository);
        npcs = new NpcManager(profiles, xpCurve);
        dummies = new DummyManager(profiles, xpCurve);
        // Kingdoms/claims/titles/wars live in memory for now (persistence is the next increment).
        titles = new TitleService();
        claims = new ClaimMap();
        kingdoms = new KingdomService(titles, claims);
        wars = new WarService();
        // Spawn can be moved while the server runs.
        getServer().getScheduler().runTaskTimer(this, this::findSpawn, 100L, 100L);
        findSpawn();
        reputation = new ReputationService();
        // Price every item before saved prices load, since those only restore onto registered items.
        getLogger().info("Economy: merchants buy " + ItemPrices.registerAll(market) + " more items besides the catalog.");
        // Restore persisted world state (kingdoms, claims, titles, wars, reputation).
        try {
            worldStore = new SqliteWorldStore(getDataFolder().toPath().resolve("world.db"));
            worldStore.load(kingdoms, claims, wars, titles, reputation);
            getLogger().info("Loaded " + kingdoms.count() + " kingdom(s) from storage.");
            worldStore.loadMarket(market);
            worldStore.loadGuilds(guilds);
            int orphans = wars.endAllExcept(kingdoms.all().stream().map(dev.minigame.rpg.kingdom.Kingdom::id).toList());
            if (orphans > 0) {
                getLogger().info("Ended " + orphans + " war(s) with kingdoms that no longer exist.");
            }
        } catch (RuntimeException e) {
            // Going on would save an empty world over everyone's kingdoms.
            getLogger().log(java.util.logging.Level.SEVERE, "Could not load the kingdoms from world.db. GrassRPG is turning "
                    + "itself off so that nothing in it is lost.", e);
            if (worldStore != null) {
                worldStore.close();
                worldStore = null;
            }
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // NPC dialogue: Groq (or any OpenAI-compatible endpoint) when configured, local fallback otherwise.
        saveDefaultConfig();
        DialogueConfig dialogueConfig = loadDialogueConfig();
        ChatClient chatClient = dialogueConfig.usable() ? new GroqChatClient(dialogueConfig) : null;
        DialogueService dialogueService = new DialogueService(new LocalDialogueParser(), chatClient, getLogger());
        int historyTurns = getConfig().getInt("dialogue.history-turns", 8);
        conversations = new ConversationManager(this, dialogueService, historyTurns);
        getServer().getPluginManager().registerEvents(conversations, this);
        getServer().getPluginManager().registerEvents(
                new dev.minigame.rpg.gui.GuiListener(), this);
        getLogger().info(chatClient != null
                ? "NPC dialogue: LLM enabled (" + dialogueConfig.model() + ")."
                : "NPC dialogue: local only (no LLM key set).");
        // Remove any RPG entities left behind by a previous run.
        npcs.despawnAll(getServer().getWorlds());
        dummies.despawnAll(getServer().getWorlds());

        getServer().getPluginManager().registerEvents(new NpcGuardian(), this);
        getServer().getPluginManager().registerEvents(this, this);
        // In case of a /reload with players already online.
        for (Player p : getServer().getOnlinePlayers()) {
            profiles.load(p.getUniqueId(), p.getName());
        }

        shops = new dev.minigame.rpg.gui.Shops(market, reputation, VILLAGE_FACTION);
        startMonsters();
        RpgCommand command = new RpgCommand(this, profiles, npcs, dummies, xpCurve, conversations, reputation, shops,
                quests, monsters, lairs);
        var rpg = getCommand("rpg");
        if (rpg != null) {
            rpg.setExecutor(command);
            rpg.setTabCompleter(command);
        }

        ledger = new CrownLedger(getDataFolder().toPath().resolve("crowns.yml"), getLogger());
        playerShops = new PlayerShops(this, profiles, kingdoms, claims);
        if (worldStore != null) {
            try {
                playerShops.restore(worldStore.loadShops(), worldStore.loadTills());
                shopsLoaded = true;
                getLogger().info("Loaded " + playerShops.count() + " player shop(s).");
            } catch (RuntimeException e) {
                // Saving now would write an empty list over everyone's shops and tills.
                getLogger().log(java.util.logging.Level.SEVERE, "Could not load the player shops; they won't be saved this run.", e);
            }
        }
        getServer().getPluginManager().registerEvents(playerShops, this);
        var shopCommand = getCommand("shop");
        if (shopCommand != null) {
            shopCommand.setExecutor(playerShops);
            shopCommand.setTabCompleter(playerShops);
        }
        getServer().getPluginManager().registerEvents(new KingdomListener(kingdoms, claims, wars, spawnZone, guilds, ledger,
                b -> playerShops.at(b) != null), this);
        for (String name : new String[] {"guild", "gc"}) {
            var cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(guildCommand);
                cmd.setTabCompleter(guildCommand);
            }
        }
        CityWorks cityWorks = new CityWorks(this, kingdoms, claims, spawnZone);
        cityWorks.resume(getDataFolder().toPath().resolve("unfinished-cities.txt"));
        getServer().getScheduler().runTaskTimer(this, ledger::save, 200L, 200L);
        KingdomCommand kingdomCommand = new KingdomCommand(kingdoms, wars, claims, titles, profiles, cityWorks,
                new SiteFinder(this, cityWorks, kingdoms), spawnZone, ledger);
        for (String name : new String[] {"kingdom", "war"}) {
            var cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(kingdomCommand);
                cmd.setTabCompleter(kingdomCommand);
            }
        }

        autosaveTask = getServer().getScheduler()
                .runTaskTimerAsynchronously(this, this::saveState, AUTOSAVE_TICKS, AUTOSAVE_TICKS);
        animationTask = getServer().getScheduler()
                .runTaskTimer(this, npcs::tickMotion, ANIMATION_TICKS, ANIMATION_TICKS);
        routineTask = getServer().getScheduler().runTaskTimer(this,
                () -> npcs.tickRoutines(conversations::isEngaged), NpcManager.ROUTINE_PERIOD, NpcManager.ROUTINE_PERIOD);
        dummyTask = getServer().getScheduler()
                .runTaskTimer(this, dummies::tick, dummies.tickPeriod(), dummies.tickPeriod());
        // These end with the plugin, when the server cancels all of its tasks.
        if (getConfig().getBoolean("kingdoms.natural", true)) {
            Crowns crowns = new Crowns(this, kingdoms, claims, cityWorks, CountryRegions.find(getServer()), ledger,
                    () -> getServer().getScheduler().runTaskAsynchronously(this, this::saveState));
            getServer().getScheduler().runTaskTimer(this, crowns::tick, 60L, Crowns.PERIOD);
            Roadworks roads = new Roadworks(this, kingdoms, claims, spawnZone, crowns);
            getServer().getScheduler().runTaskTimer(this, roads::tick, 100L, Roadworks.PERIOD);
        }
        getServer().getScheduler().runTaskTimer(this, cityWorks::tick, 1L, 1L);
        crownWars = new CrownWars(kingdoms, wars, claims, spawnZone, monsters, cityWorks, ledger);
        getServer().getPluginManager().registerEvents(crownWars, this);
        monsters.setFoes(crownWars::enemies);
        getServer().getScheduler().runTaskTimer(this, crownWars::tick, CrownWars.PERIOD, CrownWars.PERIOD);
        scars = new Scars(claims, crownWars::fighting, getDataFolder().toPath().resolve("war-damage.txt"), getLogger());
        getServer().getPluginManager().registerEvents(scars, this);
        getServer().getScheduler().runTaskTimer(this, scars::mend, Scars.PERIOD, Scars.PERIOD);
        getServer().getScheduler().runTaskTimer(this, scars::save, 600L, 600L);
        Arrivals arrivals = new Arrivals(kingdoms, wars, ledger);
        getServer().getScheduler().runTaskTimer(this, arrivals::tick, Arrivals.PERIOD, Arrivals.PERIOD);
        CityPeople cityPeople = new CityPeople(kingdoms, npcs, monsters, cityWorks, crownWars);
        getServer().getScheduler().runTaskTimer(this, cityPeople::tick, CityPeople.PERIOD, CityPeople.PERIOD);
        conversationTimeoutTask = getServer().getScheduler()
                .runTaskTimer(this, conversations::tickTimeouts, 20L, 20L);
        // Prices drift back toward base once a minute, so a rush on bread fades over a few hours.
        marketTask = getServer().getScheduler()
                .runTaskTimer(this, market::decayTick, 20L * 60L, 20L * 60L);

        carriages = new dev.minigame.rpg.carriage.Carriages(this);
        getServer().getPluginManager().registerEvents(carriages, this);
        getServer().getScheduler().runTaskTimer(this, carriages::tick, 1L, 1L);
        var carriage = getCommand("carriage");
        if (carriage != null) {
            carriage.setExecutor(carriages);
            carriage.setTabCompleter(carriages);
        }

        validateItemIds();
        getLogger().info("GrassRPG core enabled.");
    }

    private void findSpawn() {
        var at = getServer().getWorlds().get(0).getSpawnLocation();
        spawnZone.moveTo(new dev.minigame.rpg.kingdom.ChunkPos(at.getWorld().getName(), at.getBlockX() >> 4, at.getBlockZ() >> 4));
    }

    private void startMonsters() {
        Fighter fighters = new Fighter(profiles, xpCurve);
        guildCommand = new GuildCommand(guilds, kingdoms, fighters);
        fighters.setGuilds(guildCommand);
        getServer().getPluginManager().registerEvents(guildCommand, this);
        monsters = new dev.minigame.rpg.monster.Monsters(this);
        monsters.clear(getServer().getWorlds());
        quests = new QuestDesk(fighters);
        conversations.setDesk(quests::asked);
        CityWilds wilds = new CityWilds(kingdoms, claims, spawnZone, getConfig().getInt("monsters.blocks-per-level", 40));
        var regions = CountryRegions.find(getServer());
        lairs = new dev.minigame.rpg.monster.Lairs(getServer(), monsters, wilds, regions, (kind, level, where, by) -> {
            for (UUID id : by) {
                Player p = getServer().getPlayer(id);
                if (p == null) {
                    continue;
                }
                var coins = dev.minigame.rpg.economy.Money.ofCopper(CombatListener.lairCoins(level));
                fighters.profile(p).purse().deposit(coins);
                p.sendRichMessage("<gold>" + kind.displayName() + " cleared! <yellow>+" + coins
                        + "<gold>. Its chest is yours to open.");
                quests.progress(p, dev.minigame.rpg.quest.Quest.Type.LAIR, QuestDesk.counts(kind));
            }
        });
        quests.setCountry(lairs, regions);
        if (worldStore != null) {
            try {
                lairs.restore(worldStore.loadLairs());
                lairsLoaded = true;
            } catch (RuntimeException e) {
                getLogger().severe("Could not load the lairs: " + e.getMessage());
            }
        }
        var listener = new dev.minigame.rpg.monster.MonsterListener(this, monsters, wilds, regions);
        listener.adoptAll();
        CombatListener combat = new CombatListener(monsters, lairs, quests, fighters);
        getServer().getPluginManager().registerEvents(listener, this);
        getServer().getPluginManager().registerEvents(combat, this);
        getServer().getPluginManager().registerEvents(new dev.minigame.rpg.monster.Stings(this, monsters), this);
        var scheduler = getServer().getScheduler();
        scheduler.runTaskTimer(this, monsters::tick, 1L, 1L);
        if (getConfig().getBoolean("monsters.lairs", true)) {
            scheduler.runTaskTimer(this, lairs::tick, 40L, 20L);
        }
        scheduler.runTaskTimer(this, listener::roam, dev.minigame.rpg.monster.MonsterListener.ROAM_PERIOD,
                dev.minigame.rpg.monster.MonsterListener.ROAM_PERIOD);
        scheduler.runTaskTimer(this, quests::tick, 20L, 20L);
        scheduler.runTaskTimer(this, wilds::refresh, 100L, 100L);
        scheduler.runTaskTimer(this, combat::sweep, 1200L, 1200L);
        festival = new Festival(this, monsters, fighters, kingdoms, combat);
        getServer().getPluginManager().registerEvents(festival, this);
        var event = getCommand("event");
        if (event != null) {
            event.setExecutor(festival);
        }
        scheduler.runTaskTimer(this, festival::tick, 20L, 20L);
    }

    /** The chest in a lair stays shut until those who guard it are gone. */
    @EventHandler(ignoreCancelled = true)
    public void onOpenLairChest(org.bukkit.event.player.PlayerInteractEvent event) {
        var block = event.getClickedBlock();
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || block == null
                || block.getType() != org.bukkit.Material.CHEST) {
            return;
        }
        int left = lairs.guarding(block);
        if (left > 0) {
            event.setCancelled(true);
            Fighter.hint(event.getPlayer(), "Locked. Deal with its owners first (" + left + " left).",
                    net.kyori.adventure.text.format.NamedTextColor.RED);
        }
    }

    @Override
    public void onDisable() {
        if (carriages != null) {
            carriages.close();
        }
        if (crownWars != null) {
            crownWars.close();
        }
        if (festival != null) {
            festival.stop();
        }
        if (monsters != null) {
            monsters.clear(getServer().getWorlds());
        }
        if (autosaveTask != null) {
            autosaveTask.cancel();
        }
        if (animationTask != null) {
            animationTask.cancel();
        }
        if (dummyTask != null) {
            dummyTask.cancel();
        }
        if (routineTask != null) {
            routineTask.cancel();
        }
        if (conversationTimeoutTask != null) {
            conversationTimeoutTask.cancel();
        }
        if (marketTask != null) {
            marketTask.cancel();
        }
        if (npcs != null) {
            npcs.despawnAll(getServer().getWorlds());
        }
        if (dummies != null) {
            dummies.despawnAll(getServer().getWorlds());
        }
        if (scars != null) {
            scars.save();
        }
        if (ledger != null) {
            ledger.save();
        }
        saveState();
        if (repository != null) {
            repository.close();
        }
        if (worldStore != null) {
            worldStore.close();
        }
    }

    /** Warns about any recipe/good item id this server version doesn't know (typo or renamed item). */
    private void validateItemIds() {
        int bad = 0;
        for (var good : dev.minigame.rpg.economy.Goods.all()) {
            if (org.bukkit.Material.matchMaterial(good.itemId()) == null) {
                getLogger().warning("Unknown item id in the goods catalog: " + good.itemId());
                bad++;
            }
        }
        if (bad == 0) {
            getLogger().info("Economy: " + dev.minigame.rpg.economy.Goods.all().size() + " goods, all item ids valid.");
        }
    }

    /** Persist everything — player profiles and world state. Safe to call from any thread. */
    private void saveState() {
        if (profiles != null) {
            save("player profiles", profiles::saveAll);
        }
        if (worldStore != null) {
            save("kingdoms", () -> worldStore.save(kingdoms, claims, wars, titles, reputation));
            save("guilds", () -> worldStore.saveGuilds(guilds));
            save("market", () -> worldStore.saveMarket(market));
            if (shopsLoaded) {
                save("player shops", () -> worldStore.saveShops(playerShops.records(), playerShops.tills()));
            }
            if (lairsLoaded) {
                save("lairs", () -> worldStore.saveLairs(lairs.snapshot()));
            }
        }
    }

    /** One thing failing to save must not keep the rest from being saved. */
    private void save(String what, Runnable how) {
        try {
            how.run();
        } catch (RuntimeException e) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not save the " + what, e);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // ignore the off-hand half of the interaction
        }
        // A talking NPC starts a conversation; otherwise fall through to job NPCs (e.g. the baker).
        var identityId = npcs.identityIdFor(event.getRightClicked()).orElse(null);
        if (identityId != null) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            if (!conversations.isTalking(player.getUniqueId())) {
                NpcPersona persona = buildPersona(identityId, player);
                conversations.start(player, persona, identityId);
                quests.greet(player, identityId, persona.name(), persona.role());
            }
            return;
        }
        if (npcs.isMerchant(event.getRightClicked())) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            quests.greet(player, null, calledName(event.getRightClicked()), "merchant");
            PlayerProfile profile = profiles.get(player.getUniqueId())
                    .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
            shops.open(player, profile, "Market");
            return;
        }
        if (npcs.handleRightClick(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
            quests.greet(event.getPlayer(), null, calledName(event.getRightClicked()), "baker");
        }
    }

    private static String calledName(org.bukkit.entity.Entity npc) {
        var name = npc.customName();
        return name == null ? "Townsperson" : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(name);
    }

    /** Build a talking NPC's persona fresh, folding in the time of day and how it regards this player. */
    private NpcPersona buildPersona(java.util.UUID identityId, Player player) {
        var village = npcs.village();
        NpcIdentity self = village.identity(identityId).orElse(null);
        if (self == null) {
            return new NpcPersona("Villager", "villager", "friendly", "A quiet village.");
        }
        int hour = Routines.hourFromDaytimeTicks(player.getWorld().getTime());
        PlayerProfile profile = profiles.get(player.getUniqueId())
                .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
        return PersonaFactory.build(self, village.personality(identityId), village.graph(),
                village.directory(), village.routine(identityId), hour,
                reputation.tier(player.getUniqueId(), VILLAGE_FACTION), profile.dignity().tier());
    }

    private DialogueConfig loadDialogueConfig() {
        var c = getConfig();
        String envKey = System.getenv("GRASSRPG_LLM_KEY");
        String key = (envKey != null && !envKey.isBlank()) ? envKey : c.getString("dialogue.api-key", "");
        return new DialogueConfig(
                c.getBoolean("dialogue.enabled", true),
                c.getString("dialogue.provider-base-url", "https://api.groq.com/openai/v1"),
                c.getString("dialogue.model", "qwen/qwen3.8-27b"),
                key,
                c.getInt("dialogue.max-tokens", 160),
                c.getDouble("dialogue.temperature", 0.8),
                c.getInt("dialogue.timeout-seconds", 15));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // Load off the main thread so disk I/O never stalls the server.
        getServer().getScheduler().runTaskAsynchronously(this,
                () -> profiles.load(p.getUniqueId(), p.getName()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        quests.forget(id);
        getServer().getScheduler().runTaskAsynchronously(this, () -> profiles.unload(id, () -> getServer().getPlayer(id) != null));
    }

    public ProfileService profiles() {
        return profiles;
    }

    public XpCurve xpCurve() {
        return xpCurve;
    }
}
