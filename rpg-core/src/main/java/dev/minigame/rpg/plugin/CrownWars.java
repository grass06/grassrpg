package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.kingdom.WarState;
import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.Monsters;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.Site;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * How the kingdoms that were always there fight. While a players' kingdom is at war with one, each of
 * its cities is held by a garrison. Once that's beaten its captain comes out, and with the captain the
 * city falls; in the capital it's the ruler, whose defeat ends the war. Meanwhile they send raiders
 * after whoever they're at war with. Beaten kingdoms pay their victor tribute every day.
 */
final class CrownWars implements Listener {

    /** How often {@link #tick} should run. */
    static final int PERIOD = 20;
    /** How long two kingdoms leave each other alone after a war that was decided, and after a truce. */
    static final long PEACE = 24 * 3600_000L;
    static final long TRUCE = 6 * 3600_000L;
    static final Money TRIBUTE = Money.of(0, 0, 25, 0);
    /** Copper an old kingdom puts by every minute, until it has its {@link Crowns#TREASURY} again: about 43s a day. */
    private static final long REGROW = 3;
    private static final long DAY = 24 * 3600_000L;
    /** At most this many days' tribute is waiting after a quiet time. */
    private static final int ARREARS = 3;
    /** A garrison comes out when enemies are this near the city's edge. */
    private static final int ALARM = 14;
    /** Soldiers on the streets at a time, against one attacker. */
    private static final int ABOUT = 8;
    private static final int PER_RUN = 3;
    private static final int SIGHT = 25;
    /** Seconds without enemies before a garrison goes back in, and before its losses are made good. */
    private static final int QUIET = 45;
    private static final int RELIEVED = 600;
    private static final int RAID_EVERY = 11 * 60;
    private static final int RAID_LASTS = 5 * 60;
    private static final int RAID_RANGE = 2500;

    /** A city under attack by one kingdom. */
    private static final class Siege {
        final War war;
        final Kingdom defender;
        final City city;
        final CityLayout layout;
        final List<Cell> streets;
        final Set<Mob> about = new HashSet<>();
        final int strength;
        /** Those who haven't been killed yet, on the streets or not. */
        int left;
        Mob leader;
        int quiet = QUIET;
        final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        final Set<UUID> watching = new HashSet<>();

        Siege(War war, Kingdom defender, City city) {
            this.war = war;
            this.defender = defender;
            this.city = city;
            this.layout = CityWorks.layout(defender, city);
            this.streets = layout.streets().entrySet().stream().filter(e -> e.getValue() <= city.level()).map(Map.Entry::getKey).toList();
            this.strength = switch (city.level()) {
                case 1, 2 -> 6;
                case 3, 4 -> 11;
                default -> 12 + 4 * city.districts();
            };
            this.left = strength;
        }

        boolean capital() {
            return defender.capital().filter(c -> c.name().equals(city.name())).isPresent();
        }
    }

    private record Raid(War war, Set<Mob> raiders, int until) {
    }

    private final KingdomService kingdoms;
    private final WarService wars;
    private final ClaimMap claims;
    private final SpawnZone spawn;
    private final Monsters monsters;
    private final CityWorks works;
    private final CrownLedger ledger;
    private final Map<String, Siege> sieges = new HashMap<>();
    private final List<Raid> raids = new ArrayList<>();
    private final Map<UUID, Integer> nextRaid = new HashMap<>();
    private final Random rng = new Random();
    private int now;

    CrownWars(KingdomService kingdoms, WarService wars, ClaimMap claims, SpawnZone spawn, Monsters monsters, CityWorks works,
              CrownLedger ledger) {
        this.kingdoms = kingdoms;
        this.wars = wars;
        this.claims = claims;
        this.spawn = spawn;
        this.monsters = monsters;
        this.works = works;
        this.ledger = ledger;
    }

    /** What taking a city is worth. */
    static int worth(City c, boolean capital) {
        return capital ? WarService.SCORE_TO_WIN : c.level() >= CityLayout.WALL_LEVEL ? 3 : c.level() >= 3 ? 2 : 1;
    }

    /** True while there's fighting in a city, when its people stay out of sight. */
    boolean besieged(Kingdom k, City c) {
        return k.natural() && sieges.values().stream().anyMatch(s -> s.quiet < QUIET && s.defender == k && s.city.name().equals(c.name()));
    }

    /** True if this kingdom is fighting anybody. */
    boolean fighting(UUID kingdom) {
        return wars.ongoingWarsOf(kingdom).stream().anyMatch(w -> w.state() == WarState.ACTIVE);
    }

    void tick() {
        now++;
        Set<String> seen = new HashSet<>();
        for (War w : List.copyOf(wars.all())) {
            if (w.state() == WarState.ENDED) {
                ledger.over(w.id());
                nextRaid.remove(w.id());
                continue;
            }
            Kingdom natural = w.state() == WarState.ACTIVE ? natural(w) : null;
            Kingdom foe = natural == null ? null : kingdoms.byId(w.attacker().equals(natural.id()) ? w.defender() : w.attacker()).orElse(null);
            if (foe != null) {
                attack(w, natural, foe, seen);
                raid(w, natural, foe);
            }
        }
        for (var i = sieges.entrySet().iterator(); i.hasNext(); ) {
            var e = i.next();
            Siege s = e.getValue();
            if (s.war.state() != WarState.ACTIVE) {
                stop(s);
                i.remove();
            } else if (!seen.contains(e.getKey())) {
                s.quiet++;
                if (s.quiet == QUIET) {
                    stop(s);
                } else if (s.quiet > RELIEVED) {
                    i.remove();
                }
            }
        }
        raids.removeIf(r -> {
            r.raiders.removeIf(m -> !m.isValid());
            if (now < r.until && !r.raiders.isEmpty() && r.war.state() == WarState.ACTIVE) {
                return false;
            }
            r.raiders.forEach(monsters::remove);
            return true;
        });
        if (now % 60 == 0) {
            collect();
        }
    }

    private Kingdom natural(War w) {
        return Kingdom.isNatural(w.defender()) ? kingdoms.byId(w.defender()).orElse(null)
                : Kingdom.isNatural(w.attacker()) ? kingdoms.byId(w.attacker()).orElse(null) : null;
    }

    private static boolean fair(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    private static List<Player> online(Kingdom k) {
        return k.members().keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }

    private static void tell(Kingdom k, String message) {
        online(k).forEach(p -> p.sendRichMessage(message));
    }

    private static int level(Location at) {
        Location home = at.getWorld().getSpawnLocation();
        return 7 + (int) (Math.hypot(at.getX() - home.getX(), at.getZ() - home.getZ()) / 120);
    }

    // ------------------------------------------------------------------ sieges

    private void attack(War w, Kingdom k, Kingdom foe, Set<String> seen) {
        List<Player> foes = online(foe).stream().filter(CrownWars::fair).toList();
        if (foes.isEmpty()) {
            return;
        }
        for (City c : k.cities()) {
            if (w.state() != WarState.ACTIVE || ledger.fallen(w.id(), c.name()) || works.busy(k, c)) {
                continue;
            }
            CityLayout layout = CityWorks.layout(k, c);
            List<Player> here = foes.stream().filter(p -> p.getWorld().getName().equals(c.world())
                    && Math.abs(p.getX() - c.x()) <= layout.reachX(c.level()) + ALARM
                    && Math.abs(p.getZ() - c.z()) <= layout.reachZ(c.level()) + ALARM && p.getY() > c.y() - 20).toList();
            if (here.isEmpty()) {
                continue;
            }
            String key = w.id() + "/" + c.name();
            Siege s = sieges.computeIfAbsent(key, n -> new Siege(w, k, c));
            if (s.quiet >= QUIET) {
                for (Player p : here) {
                    p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 2f, 0.7f);
                    p.sendRichMessage("<red>The alarm bells of <white>" + c.name() + "</white> are ringing! <gray>Beat its garrison, and then "
                            + (s.capital() ? Crowns.ruler(k) : "its captain") + ".");
                }
            }
            s.quiet = 0;
            seen.add(key);
            fight(s, here);
        }
    }

    private void fight(Siege s, List<Player> here) {
        World world = here.get(0).getWorld();
        s.about.removeIf(m -> !m.isValid()); // whoever died has been counted; the rest have only lost sight of us
        if (s.leader != null && !s.leader.isValid()) {
            s.leader = null;
        }
        if (s.left > 0) {
            int want = Math.min(s.left, ABOUT + 3 * (here.size() - 1)) - s.about.size();
            for (int i = 0; i < Math.min(want, PER_RUN); i++) {
                Location spot = street(s, world, here.get(rng.nextInt(here.size())));
                if (spot != null) {
                    s.about.add(monsters.spawn(soldier(s.city), spot, level(spot) + rng.nextInt(3) - 1, s.defender.id(), null));
                }
            }
        } else if (s.leader == null) {
            lead(s, world, here);
        }
        // They know where you are: there are houses in the way, and they'd never see anybody.
        for (Mob m : s.about) {
            if (m.getTarget() == null) {
                here.stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(m.getLocation())))
                        .filter(p -> p.getLocation().distanceSquared(m.getLocation()) < SIGHT * SIGHT).ifPresent(m::setTarget);
            }
        }
        s.bar.name(Component.text("Siege of " + s.city.name() + ": " + (s.left > 0
                ? s.left + (s.left == 1 ? " defender" : " defenders") + " left"
                : (s.capital() ? Crowns.ruler(s.defender) : "the captain") + " has come out"), NamedTextColor.RED));
        s.bar.progress((float) s.left / s.strength);
        Set<UUID> near = new HashSet<>();
        for (Player p : here) {
            near.add(p.getUniqueId());
            p.showBossBar(s.bar); // again after they've died or rejoined, which does no harm
            s.watching.add(p.getUniqueId());
        }
        s.watching.removeIf(id -> {
            if (near.contains(id)) {
                return false;
            }
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.hideBossBar(s.bar);
            }
            return true;
        });
    }

    private MonsterKind soldier(City c) {
        int roll = rng.nextInt(10);
        return roll < 4 ? MonsterKind.LONGBOWMAN : roll < 6 && c.level() >= 4 ? MonsterKind.KNIGHT : MonsterKind.SOLDIER;
    }

    /** Somewhere on the streets near a player, but not on top of them. */
    private Location street(Siege s, World world, Player near) {
        for (int i = 0; i < 120; i++) {
            Cell c = s.streets.get(rng.nextInt(s.streets.size()));
            int x = s.city.x() + c.x();
            int z = s.city.z() + c.z();
            double far = Math.hypot(x - near.getX(), z - near.getZ());
            if (far < 11 || far > 34 + i / 4.0 || !world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Location spot = standing(world, x, z, s.city.y());
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    private static Location standing(World world, int x, int z, int nearY) {
        Site.Surface ground = Site.surface(world, x, z, nearY);
        if (ground == null) {
            return null;
        }
        Block feet = world.getBlockAt(x, ground.y() + 1, z);
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable() && feet.getRelative(0, -1, 0).isSolid()
                ? feet.getLocation().add(0.5, 0, 0.5) : null;
    }

    /** The garrison is beaten: now whoever leads it comes out through the castle gate. */
    private void lead(Siege s, World world, List<Player> here) {
        CityLayout.Plot castle = s.layout.castle();
        Location spot = null;
        for (int step = 2; step < 5 && spot == null; step++) {
            Cell gate = castle.place(castle.width() / 2, -step);
            int x = s.city.x() + gate.x();
            int z = s.city.z() + gate.z();
            spot = world.isChunkLoaded(x >> 4, z >> 4) ? standing(world, x, z, s.city.y()) : null;
        }
        if (spot == null) {
            spot = street(s, world, here.get(0)); // the gate is blocked, or far away
        }
        if (spot == null) {
            return;
        }
        boolean king = s.capital();
        String name = king ? Crowns.ruler(s.defender) + " of " + s.defender.name() : "Captain of " + s.city.name();
        s.leader = monsters.spawn(king ? MonsterKind.CROWNED_HEAD : MonsterKind.CAPTAIN, spot, level(spot) + 2, s.defender.id(), name);
        s.leader.setRemoveWhenFarAway(false);
        for (Player p : here) {
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 30f, 0.9f);
            p.sendRichMessage("<gold>" + name + "</gold> <red>comes out of the castle at <white>" + spot.getBlockX() + ", " + spot.getBlockZ()
                    + "</white>!");
        }
    }

    /** Everybody goes back in. */
    private void stop(Siege s) {
        s.about.forEach(monsters::remove);
        s.about.clear();
        if (s.leader != null && s.leader.isValid()) {
            monsters.remove(s.leader);
        }
        s.leader = null;
        for (UUID id : s.watching) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.hideBossBar(s.bar);
            }
        }
        s.watching.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Mob m) || monsters.banner(m).isEmpty()) {
            return;
        }
        for (Siege s : List.copyOf(sieges.values())) {
            if (s.about.remove(m)) {
                s.left = Math.max(0, s.left - 1);
            } else if (m.equals(s.leader)) {
                fall(s);
            }
        }
    }

    private void fall(Siege s) {
        s.leader = null;
        sieges.values().remove(s);
        stop(s);
        if (s.war.state() != WarState.ACTIVE) {
            return;
        }
        ledger.fall(s.war.id(), s.city.name());
        UUID winner = s.war.attacker().equals(s.defender.id()) ? s.war.defender() : s.war.attacker();
        WarService.KillResult r = wars.score(s.war, winner, worth(s.city, s.capital()));
        kingdoms.byId(winner).ifPresent(foe -> tell(foe, "<gold><b>" + s.city.name() + "</b> has fallen! <gray>(+" + r.points() + ") <white>"
                + s.war.scoreOf(winner) + " - " + s.war.scoreOf(s.defender.id()) + " <gray>(first to " + WarService.SCORE_TO_WIN + ")"));
        if (r.decided()) {
            WarConclusion.conclude(s.war, kingdoms, claims, ledger);
        }
    }

    /** Soldiers win their kingdom a point for everyone they kill. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(PlayerDeathEvent e) {
        Entity by = e.getDamageSource().getCausingEntity();
        Optional<UUID> banner = by == null ? Optional.empty() : monsters.banner(by);
        Kingdom mine = kingdoms.kingdomOf(e.getEntity().getUniqueId()).orElse(null);
        if (banner.isEmpty() || mine == null) {
            return;
        }
        wars.recordKill(banner.get(), mine.id(), false).ifPresent(r -> {
            String name = kingdoms.byId(banner.get()).map(Kingdom::name).orElse("The enemy");
            tell(mine, "<red>" + name + " scores for the death of " + e.getEntity().getName() + " <gray>(+" + r.points() + ") <white>"
                    + r.war().scoreOf(mine.id()) + " - " + r.war().scoreOf(banner.get()) + " <gray>(first to " + WarService.SCORE_TO_WIN + ")");
            if (r.decided()) {
                WarConclusion.conclude(r.war(), kingdoms, claims, ledger);
            }
        });
    }

    /** Soldiers leave everyone alone who isn't their enemy, unless they're attacked. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (!(e.getTarget() instanceof Player p) || e.getReason() == TargetReason.TARGET_ATTACKED_ENTITY) {
            return;
        }
        Optional<UUID> banner = monsters.banner(e.getEntity());
        if (banner.isPresent() && !enemies(banner.get(), p)) {
            e.setCancelled(true);
        }
    }

    boolean enemies(UUID natural, Player p) {
        return kingdoms.kingdomOf(p.getUniqueId()).flatMap(k -> wars.ongoingWarBetween(k.id(), natural))
                .filter(w -> w.state() == WarState.ACTIVE).isPresent();
    }

    // ------------------------------------------------------------------ raids

    private void raid(War w, Kingdom k, Kingdom foe) {
        int at = nextRaid.computeIfAbsent(w.id(), id -> now + RAID_EVERY / 2 + rng.nextInt(RAID_EVERY / 2));
        if (now < at) {
            return;
        }
        nextRaid.put(w.id(), now + RAID_EVERY + rng.nextInt(RAID_EVERY / 2));
        City seat = k.capital().orElse(null);
        if (seat == null) {
            return;
        }
        List<Player> outside = online(foe).stream().filter(p -> fair(p) && p.getWorld().getName().equals(seat.world())
                && Math.hypot(p.getX() - seat.x(), p.getZ() - seat.z()) < RAID_RANGE && p.getLocation().getBlock().getLightFromSky() > 8
                && !spawn.reserves(new ChunkPos(seat.world(), p.getLocation().getBlockX() >> 4, p.getLocation().getBlockZ() >> 4))
                && sieges.values().stream().noneMatch(s -> s.watching.contains(p.getUniqueId()))).toList();
        if (outside.isEmpty()) {
            return;
        }
        Player target = outside.get(rng.nextInt(outside.size()));
        int friends = target.getLocation().getNearbyPlayers(30, p -> enemies(k.id(), p)).size();
        int size = 3 + Math.clamp(friends - 1, 0, 3);
        Set<Mob> raiders = new HashSet<>();
        double angle = rng.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 24 && raiders.size() < size; i++) {
            double a = angle + (rng.nextDouble() - 0.5) * 0.5;
            double far = 22 + rng.nextInt(4); // near enough to see whom they're after
            int x = (int) Math.floor(target.getX() + Math.cos(a) * far);
            int z = (int) Math.floor(target.getZ() + Math.sin(a) * far);
            if (!target.getWorld().isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Location spot = standing(target.getWorld(), x, z, target.getWorld().getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES));
            if (spot != null) {
                Mob m = monsters.spawn(raiders.isEmpty() ? MonsterKind.KNIGHT : raiders.size() % 2 == 0 ? MonsterKind.LONGBOWMAN : MonsterKind.SOLDIER,
                        spot, level(spot) + rng.nextInt(3) - 1, k.id(), null);
                m.setTarget(target);
                raiders.add(m);
            }
        }
        if (!raiders.isEmpty()) {
            raids.add(new Raid(w, raiders, now + RAID_LASTS));
            target.playSound(target.getLocation(), Sound.EVENT_RAID_HORN, 30f, 1.2f);
            target.sendRichMessage("<red>Raiders from <white>" + k.name() + "</white> have found you!");
        }
    }

    // ------------------------------------------------------------------ tribute

    private void collect() {
        for (Kingdom k : kingdoms.all()) {
            long short_ = Crowns.TREASURY.copper() - k.treasury().balance().copper();
            if (k.natural() && short_ > 0) {
                k.treasury().deposit(Money.ofCopper(Math.min(REGROW, short_)));
            }
        }
        long time = System.currentTimeMillis();
        ledger.overlords().forEach((vassal, lord) -> {
            Kingdom from = kingdoms.byId(vassal).orElse(null);
            Kingdom to = kingdoms.byId(lord).orElse(null);
            if (from == null || to == null) {
                ledger.free(vassal);
                return;
            }
            long days = (time - ledger.lastPaid(vassal)) / DAY;
            if (days < 1) {
                return;
            }
            Money sum = Money.ofCopper(TRIBUTE.copper() * Math.min(days, ARREARS));
            to.treasury().deposit(sum);
            ledger.paid(vassal, time);
            tell(to, "<gold><white>" + from.name() + "</white> has paid its tribute: <yellow>" + sum + "</yellow> for the treasury of <white>"
                    + to.name() + "</white>.");
        });
    }

    /** Takes every bar off the screen, and the soldiers off the streets. */
    void close() {
        sieges.values().forEach(this::stop);
        sieges.clear();
        raids.forEach(r -> r.raiders.stream().filter(Mob::isValid).forEach(monsters::remove));
        raids.clear();
    }
}
