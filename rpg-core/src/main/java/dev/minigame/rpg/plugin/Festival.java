package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.gui.GuiFont;
import dev.minigame.rpg.gui.RpgMenu;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.Monsters;
import dev.minigame.rpg.season.FestivalItems;
import dev.minigame.rpg.season.Season;
import dev.minigame.rpg.season.TokenOdds;
import dev.minigame.rpg.monster.Scaling;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Function;

/**
 * The season's festival: tokens from monsters, a stall to spend them at ({@code /event}), and every so
 * often a horde marching on a city near someone who's playing.
 */
final class Festival implements Listener, CommandExecutor {

    /** Share of the plugin's own monsters that carry a token. */
    private static final int BOSS_TOKENS = 5;
    private static final long FIRST_MS = 20 * 60_000L;
    private static final long EVERY_MS = 60 * 60_000L;
    private static final long RETRY_MS = 5 * 60_000L;
    /** How far from a player a city can be to be invaded. */
    private static final int REACH = 400;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);

    /** What the stall sells, for how many tokens. */
    private record Reward(int slot, int cost, String what, Function<Season.Time, ItemStack> make, long copper) {
    }

    private static final List<Reward> REWARDS = List.of(
            new Reward(11, 40, "the season's hat", FestivalItems::hat, 0),
            new Reward(12, 15, "a golden apple", t -> new ItemStack(Material.GOLDEN_APPLE), 0),
            new Reward(13, 8, "five bottles o' enchanting", t -> new ItemStack(Material.EXPERIENCE_BOTTLE, 5), 0),
            new Reward(14, 4, "sixteen fireworks", t -> new ItemStack(Material.FIREWORK_ROCKET, 16), 0),
            new Reward(15, 10, "a purse of five silver", t -> null, 500));

    private final Plugin plugin;
    private final Monsters monsters;
    private final Fighter fighters;
    private final KingdomService kingdoms;
    private final Random rng = new Random();
    private final CombatListener combat;
    private Invasion invasion;
    private long nextInvasion = System.currentTimeMillis() + FIRST_MS;

    Festival(Plugin plugin, Monsters monsters, Fighter fighters, KingdomService kingdoms, CombatListener combat) {
        this.combat = combat;
        this.plugin = plugin;
        this.monsters = monsters;
        this.fighters = fighters;
        this.kingdoms = kingdoms;
    }

    static Season.Time now() {
        return Season.at(LocalDate.now());
    }

    // ------------------------------------------------------------------ the horde

    /** Runs every second. */
    void tick() {
        if (invasion != null) {
            invasion.tick();
            if (invasion.over()) {
                invasion = null;
                nextInvasion = System.currentTimeMillis() + EVERY_MS;
            }
            return;
        }
        if (System.currentTimeMillis() >= nextInvasion) {
            nextInvasion = System.currentTimeMillis() + (start(null) ? EVERY_MS : RETRY_MS);
        }
    }

    /** Sends a horde at a city near someone (near {@code near}, if given); returns whether it did. */
    private boolean start(Player near) {
        List<Player> who = new ArrayList<>(near != null ? List.of(near) : List.copyOf(plugin.getServer().getOnlinePlayers()));
        Collections.shuffle(who, rng);
        for (Player p : who) {
            if (p.getWorld().getEnvironment() != World.Environment.NORMAL
                    || p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE && near == null) {
                continue;
            }
            City best = null;
            double bestD = (double) REACH * REACH;
            for (Kingdom k : kingdoms.all()) {
                for (City c : k.cities()) {
                    if (c.world().equals(p.getWorld().getName())) {
                        double d = Math.pow(c.x() - p.getX(), 2) + Math.pow(c.z() - p.getZ(), 2);
                        if (d < bestD) {
                            best = c;
                            bestD = d;
                        }
                    }
                }
            }
            if (best == null) {
                continue;
            }
            Invasion i = Invasion.at(plugin.getServer(), monsters, fighters, now(), best, rng);
            if (i != null) {
                invasion = i;
                i.begin();
                return true;
            }
        }
        return false;
    }

    void stop() {
        if (invasion != null) {
            invasion.stop();
            invasion = null;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent e) {
        if (invasion != null && invasion.invader(e.getEntity().getUniqueId())
                && e.getDamageSource().getCausingEntity() instanceof Player p) {
            invasion.foughtBy(p);
        }
    }

    // ------------------------------------------------------------------ tokens

    @EventHandler(priority = EventPriority.NORMAL)
    public void onDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || mob.getKiller() == null || !monsters.isOwn(mob) || monsters.bred(mob)) {
            return;
        }
        boolean boss = monsters.kind(mob).filter(MonsterKind::isBoss).isPresent();
        if (boss) {
            e.getDrops().add(FestivalItems.tokens(now(), BOSS_TOKENS));
        } else if (rng.nextDouble() < odds(mob.getKiller(), mob)) {
            e.getDrops().add(FestivalItems.tokens(now(), 1));
        }
    }

    /** The killer's chance of a token: less for prey far below them and for a farmed-out spot. */
    private double odds(Player killer, Mob mob) {
        int level = monsters.level(mob);
        double worth = Scaling.worth(fighters.best(killer), level) * combat.fatigue(killer, mob.getX(), mob.getZ());
        return TokenOdds.of(level, monsters.weight(mob), worth);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (FestivalItems.festive(e.getItemInHand())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix()) {
            if (FestivalItems.festive(i)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) {
                Season.Time t = now();
                p.sendRichMessage("<aqua>" + t.season().symbol() + " " + t.season().festival() + " is on until " + DAY.format(t.end())
                        + "! <gray>Monsters drop " + t.season().token() + "s, and hordes march on the cities. See <white>/event</white>.");
            }
        }, 80L);
    }

    // ------------------------------------------------------------------ /event

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("start") || sub.equals("stop")) {
            if (!sender.hasPermission("rpg.admin")) {
                sender.sendRichMessage("<red>Only admins can do that.");
                return true;
            }
            if (sub.equals("stop")) {
                stop();
                nextInvasion = System.currentTimeMillis() + EVERY_MS;
                sender.sendRichMessage("<gray>Called off.");
            } else if (invasion != null) {
                sender.sendRichMessage("<red>A horde is already out, at " + invasion.city.name() + ".");
            } else if (!start(sender instanceof Player p ? p : null)) {
                sender.sendRichMessage("<red>No city near enough, or no ground outside it to come from.");
            }
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can visit the festival stall.");
            return true;
        }
        player.openInventory(new Stall(player).getInventory());
        return true;
    }

    private String nextHorde() {
        if (invasion != null) {
            return "A horde is attacking " + invasion.city.name() + " (" + invasion.city.x() + ", " + invasion.city.z() + ") now!";
        }
        long minutes = Math.max(1, (nextInvasion - System.currentTimeMillis() + 59_999) / 60_000);
        return "The next horde comes in about " + minutes + " minute" + (minutes == 1 ? "" : "s") + ".";
    }

    private static Component plain(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }

    /** The festival stall: what's on, and what tokens buy. */
    private final class Stall implements RpgMenu {

        private final Season.Time time = now();
        private final Inventory inventory;

        Stall(Player player) {
            Season s = time.season();
            inventory = Bukkit.createInventory(this, 27, GuiFont.plain(player.getUniqueId())
                    ? Component.text(s.festival()) : GuiFont.scrollTitle(s.festival()));
            ItemStack info = FestivalItems.tokens(time, 1);
            info.editMeta(m -> {
                m.displayName(plain(s.symbol() + " " + s.festival(), NamedTextColor.AQUA));
                m.lore(List.of(plain(s.story(), NamedTextColor.GRAY),
                        plain("On until " + DAY.format(time.end()) + " (" + time.daysLeft(LocalDate.now()) + " days).", NamedTextColor.GRAY),
                        plain("Monsters drop " + s.token() + "s; a horde's boss drops " + BOSS_TOKENS + ".", NamedTextColor.GRAY),
                        plain(nextHorde(), NamedTextColor.YELLOW),
                        plain("You have " + FestivalItems.count(player.getInventory(), time) + " " + s.token() + "s.", NamedTextColor.WHITE)));
            });
            inventory.setItem(4, info);
            for (Reward r : REWARDS) {
                ItemStack icon = r.copper() > 0 ? new ItemStack(Material.GOLD_NUGGET) : r.make().apply(time);
                icon.editMeta(m -> {
                    List<Component> lore = new ArrayList<>();
                    if (m.lore() != null) {
                        lore.addAll(m.lore());
                    }
                    if (r.copper() > 0) {
                        m.displayName(plain("Purse of " + Money.ofCopper(r.copper()), NamedTextColor.YELLOW));
                    }
                    lore.add(Component.empty());
                    lore.add(plain("Costs " + r.cost() + " " + s.token() + "s", NamedTextColor.AQUA));
                    lore.add(plain("Click to trade", NamedTextColor.DARK_GRAY));
                    m.lore(lore);
                });
                inventory.setItem(r.slot(), icon);
            }
        }

        @Override
        public void handleClick(int rawSlot, ClickType click, Player player) {
            if (click != ClickType.LEFT && click != ClickType.RIGHT) {
                return;
            }
            for (Reward r : REWARDS) {
                if (r.slot() == rawSlot) {
                    trade(r, player);
                }
            }
        }

        private void trade(Reward r, Player player) {
            Season s = time.season();
            if (!time.id().equals(now().id())) {
                player.closeInventory();
                return; // the season turned while the stall was open
            }
            if (!FestivalItems.take(player.getInventory(), time, r.cost())) {
                player.sendRichMessage("<red>That takes " + r.cost() + " " + s.token() + "s, and you have "
                        + FestivalItems.count(player.getInventory(), time) + ".");
                return;
            }
            player.closeInventory(); // so a hasty double click doesn't buy twice
            if (r.copper() > 0) {
                fighters.profile(player).purse().deposit(Money.ofCopper(r.copper()));
            } else {
                player.getInventory().addItem(r.make().apply(time)).values()
                        .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
            }
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
            player.sendRichMessage("<aqua>" + s.symbol() + " <green>Traded " + r.cost() + " " + s.token() + "s for " + r.what() + ".");
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
