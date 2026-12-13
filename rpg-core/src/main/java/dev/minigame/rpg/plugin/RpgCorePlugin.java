package dev.minigame.rpg.plugin;

import dev.minigame.rpg.combat.DummyManager;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.npc.NpcManager;
import dev.minigame.rpg.profile.ProfileRepository;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.persistence.SqliteProfileRepository;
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

    private static final long ANIMATION_TICKS = 10L; // must match NpcManager's keyframe period

    private final XpCurve xpCurve = new StandardXpCurve();
    private ProfileRepository repository;
    private ProfileService profiles;
    private NpcManager npcs;
    private DummyManager dummies;
    private TitleService titles;
    private ClaimMap claims;
    private KingdomService kingdoms;
    private WarService wars;
    private BukkitTask autosaveTask;
    private BukkitTask animationTask;
    private BukkitTask dummyTask;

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
        // Remove any RPG entities left behind by a previous run.
        npcs.despawnAll(getServer().getWorlds());
        dummies.despawnAll(getServer().getWorlds());

        getServer().getPluginManager().registerEvents(this, this);
        // In case of a /reload with players already online.
        for (Player p : getServer().getOnlinePlayers()) {
            profiles.load(p.getUniqueId(), p.getName());
        }

        RpgCommand command = new RpgCommand(this, profiles, npcs, dummies, xpCurve);
        var rpg = getCommand("rpg");
        if (rpg != null) {
            rpg.setExecutor(command);
            rpg.setTabCompleter(command);
        }

        KingdomCommand kingdomCommand = new KingdomCommand(kingdoms, wars, claims, titles);
        for (String name : new String[] {"kingdom", "war"}) {
            var cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(kingdomCommand);
                cmd.setTabCompleter(kingdomCommand);
            }
        }

        autosaveTask = getServer().getScheduler()
                .runTaskTimerAsynchronously(this, profiles::saveAll, AUTOSAVE_TICKS, AUTOSAVE_TICKS);
        animationTask = getServer().getScheduler()
                .runTaskTimer(this, npcs::tickAnimations, ANIMATION_TICKS, ANIMATION_TICKS);
        dummyTask = getServer().getScheduler()
                .runTaskTimer(this, dummies::tick, dummies.tickPeriod(), dummies.tickPeriod());

        getLogger().info("GrassRPG core enabled.");
    }

    @Override
    public void onDisable() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
        }
        if (animationTask != null) {
            animationTask.cancel();
        }
        if (dummyTask != null) {
            dummyTask.cancel();
        }
        if (npcs != null) {
            npcs.despawnAll(getServer().getWorlds());
        }
        if (dummies != null) {
            dummies.despawnAll(getServer().getWorlds());
        }
        if (profiles != null) {
            profiles.saveAll();
        }
        if (repository != null) {
            repository.close();
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // ignore the off-hand half of the interaction
        }
        if (npcs.handleRightClick(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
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
        getServer().getScheduler().runTaskAsynchronously(this, () -> profiles.unload(id));
    }

    public ProfileService profiles() {
        return profiles;
    }

    public XpCurve xpCurve() {
        return xpCurve;
    }
}
