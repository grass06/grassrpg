package dev.minigame.rpg.monster;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.LairMap.Spot;
import dev.minigame.rpg.monster.LairMap.Square;
import dev.minigame.rpg.worldgen.LairBuilder;
import dev.minigame.rpg.worldgen.LairBuilder.Built;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The lairs of the wilds. One is built when a player first comes near its place on the {@link LairMap},
 * and whoever lives there is only in the world while players are around. Once all of them are slain its
 * chest fills with treasure, and after a while new ones move in.
 */
public final class Lairs {

    /** How long a lair stays empty after it was cleared. */
    public static final long EMPTY_MS = 45 * 60_000L;
    private static final int BUILD_NEAR = 40;
    private static final int BUILD_FAR = 130;
    private static final int WAKE = 60;
    private static final int SLEEP = 96;
    private static final int LEASH = 36;

    /**
     * What has to be remembered about a lair.
     *
     * @param attempt which of its possible places is next, or the one it stands on
     * @param centre  x, y, z where it stands, or null if it hasn't been built
     * @param chest   x, y, z of its chest, or null
     */
    public record Saved(String world, int squareX, int squareZ, int attempt, int[] centre, int[] chest, long clearedAt) {
    }

    /** A lair's inhabitants have all been slain by these players. */
    public interface Cleared {
        void cleared(LairKind kind, int level, Location where, Set<UUID> by);
    }

    private static final class Lair {
        final World world;
        final Square square;
        final LairKind kind;
        /** The first of its places not yet found unfit, or the one it stands on. */
        volatile int attempt;
        /** Places looked at since the server started that won't do. */
        final java.util.BitSet unfit = new java.util.BitSet();
        volatile int[] centre;
        volatile int[] chest;
        volatile long clearedAt;
        final Set<Mob> crew = new HashSet<>();
        final Set<UUID> fighters = new HashSet<>();
        boolean awake;
        /** Some of the crew went missing without being slain, so it can't be called cleared. */
        boolean lost;
        int level;

        Lair(World world, Square square) {
            this.world = world;
            this.square = square;
            this.kind = LairMap.kind(world.getSeed(), square);
        }

        Location at() {
            return new Location(world, centre[0] + 0.5, centre[1], centre[2] + 0.5);
        }
    }

    private record Key(String world, Square square) {
    }

    private final Server server;
    private final Monsters monsters;
    private final Wilds wilds;
    private final Cleared cleared;
    private final Map<Key, Lair> lairs = new ConcurrentHashMap<>();
    private final Random rng = new Random();

    public Lairs(Server server, Monsters monsters, Wilds wilds, Cleared cleared) {
        this.server = server;
        this.monsters = monsters;
        this.wilds = wilds;
        this.cleared = cleared;
    }

    private Lair lair(World world, Square s) {
        return lairs.computeIfAbsent(new Key(world.getName(), s), k -> new Lair(world, s));
    }

    public List<Saved> snapshot() {
        return lairs.values().stream().filter(l -> l.centre != null || l.attempt > 0)
                .map(l -> new Saved(l.world.getName(), l.square.x(), l.square.z(), l.attempt, l.centre, l.chest, l.clearedAt)).toList();
    }

    public void restore(Collection<Saved> saved) {
        for (Saved s : saved) {
            World world = server.getWorld(s.world);
            if (world != null) {
                Lair l = lair(world, new Square(s.squareX, s.squareZ));
                l.attempt = s.attempt;
                l.centre = s.centre;
                l.chest = s.chest;
                l.clearedAt = s.clearedAt;
            }
        }
    }

    /** Runs once a second. */
    public void tick() {
        boolean built = false;
        Set<Lair> near = new HashSet<>();
        for (World world : server.getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL || world.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            for (Player p : world.getPlayers()) {
                Square s = Square.at(p.getLocation().getBlockX(), p.getLocation().getBlockZ());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        near.add(lair(world, new Square(s.x() + dx, s.z() + dz)));
                    }
                }
            }
        }
        for (Lair l : near) {
            if (l.centre == null) {
                built = built || tryBuild(l);
            } else if (!l.awake && System.currentTimeMillis() - l.clearedAt > EMPTY_MS
                    && nearest(l.world, l.centre[0], l.centre[2]) < WAKE && wilds.wilderness(l.at())) {
                wake(l);
            }
        }
        lairs.values().stream().filter(l -> l.awake).forEach(this::watch);
    }

    /** Blocks to the nearest player who isn't a spectator. */
    private static double nearest(World world, int x, int z) {
        double best = Double.MAX_VALUE;
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                best = Math.min(best, Math.hypot(p.getLocation().getX() - x, p.getLocation().getZ() - z));
            }
        }
        return best;
    }

    /** True if it looked at the land, whether or not it could build there. */
    private boolean tryBuild(Lair l) {
        if (l.attempt >= LairMap.TRIES) {
            return false;
        }
        for (int i = l.attempt; i < LairMap.TRIES; i++) {
            if (!l.unfit.get(i) && tryBuild(l, i)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryBuild(Lair l, int attempt) {
        Spot spot = LairMap.spot(l.world.getSeed(), l.square, attempt);
        double d = nearest(l.world, spot.x(), spot.z());
        if (d < BUILD_NEAR || d > BUILD_FAR) {
            return false;
        }
        int r = LairBuilder.CLEARANCE;
        for (int x = spot.x() - r >> 4; x <= spot.x() + r >> 4; x++) {
            for (int z = spot.z() - r >> 4; z <= spot.z() + r >> 4; z++) {
                if (!l.world.isChunkLoaded(x, z)) {
                    return false;
                }
            }
        }
        LairBuilder.Shape shape = switch (l.kind) {
            case BANDIT_CAMP -> LairBuilder.Shape.CAMP;
            case KINGS_CAMP -> LairBuilder.Shape.GREAT_CAMP;
            case WOLF_DEN -> LairBuilder.Shape.DEN;
            case GREAT_DEN -> LairBuilder.Shape.GREAT_DEN;
            case STONE_CIRCLE -> LairBuilder.Shape.CIRCLE;
        };
        Optional<Built> built = wilds.wilderness(new Location(l.world, spot.x(), 64, spot.z()))
                ? LairBuilder.build(l.world, spot.x(), spot.z(), shape, l.world.getSeed() ^ spot.hashCode()) : Optional.empty();
        if (built.isPresent()) {
            l.attempt = attempt;
            l.centre = numbers(built.get().centre());
            l.chest = numbers(built.get().chest());
        } else {
            l.unfit.set(attempt);
            while (l.unfit.get(l.attempt)) {
                l.attempt++;
            }
        }
        return true;
    }

    private static int[] numbers(Location at) {
        return new int[] {at.getBlockX(), at.getBlockY(), at.getBlockZ()};
    }

    private void wake(Lair l) {
        if (!l.world.isChunkLoaded(l.centre[0] >> 4, l.centre[2] >> 4)) {
            return;
        }
        l.awake = true;
        l.lost = false;
        l.fighters.clear();
        l.level = Scaling.clamp(wilds.level(l.at()) + (l.kind.boss().isPresent() ? 4 : 1));
        List<MonsterKind> who = new ArrayList<>();
        l.kind.boss().ifPresent(who::add);
        switch (l.kind) {
            case BANDIT_CAMP, KINGS_CAMP -> {
                for (int i = 0; i < 3 + l.level / 15; i++) {
                    who.add(MonsterKind.BANDIT);
                }
                who.add(MonsterKind.BANDIT_ARCHER);
                if (l.level >= 8) {
                    who.add(MonsterKind.BRUTE);
                }
            }
            case WOLF_DEN, GREAT_DEN -> {
                for (int i = 0; i < 4 + l.level / 15; i++) {
                    who.add(MonsterKind.DIRE_WOLF);
                }
            }
            case STONE_CIRCLE -> {
            }
        }
        for (MonsterKind k : who) {
            Location spot = null;
            for (int i = 0; i < 10 && spot == null; i++) {
                double a = rng.nextDouble() * Math.PI * 2;
                double r = k.isBoss() ? 2 : 3 + rng.nextInt(5);
                spot = Places.standing(l.at().add(Math.cos(a) * r, 1, Math.sin(a) * r));
            }
            Mob mob = monsters.spawn(k, spot == null ? l.at() : spot, k.isBoss() ? l.level : l.level - rng.nextInt(2));
            mob.setRemoveWhenFarAway(false);
            l.crew.add(mob);
        }
    }

    private void watch(Lair l) {
        l.crew.removeIf(m -> {
            if (!m.isValid()) {
                l.lost = true;
                return true;
            }
            return false;
        });
        boolean deserted = nearest(l.world, l.centre[0], l.centre[2]) > SLEEP;
        if (deserted || l.crew.isEmpty()) {
            l.crew.forEach(monsters::remove);
            l.crew.clear();
            l.awake = false;
            return;
        }
        Location home = l.at();
        for (Mob m : l.crew) {
            double d = m.getLocation().distance(home);
            if (d > LEASH * 1.6) {
                m.teleport(home);
                m.setTarget(null);
            } else if (d > LEASH || m.getTarget() == null && d > 10) {
                m.getPathfinder().moveTo(home, 1.0);
            }
        }
    }

    /** Called for every monster slain, with the players who fought it. */
    public void slain(Mob mob, Set<UUID> by) {
        for (Lair l : lairs.values()) {
            if (l.crew.remove(mob)) {
                l.fighters.addAll(by);
                if (l.crew.isEmpty() && !l.lost) {
                    l.awake = false;
                    l.clearedAt = System.currentTimeMillis();
                    if (!l.fighters.isEmpty()) {
                        reward(l);
                        cleared.cleared(l.kind, l.level, l.at(), Set.copyOf(l.fighters));
                    }
                }
                return;
            }
        }
    }

    private void reward(Lair l) {
        Block at = l.world.getBlockAt(l.chest[0], l.chest[1], l.chest[2]);
        if (at.isEmpty()) {
            at.setType(Material.CHEST, false);
        }
        for (Loot.Drop d : Loot.chest(l.level, l.kind.boss().isPresent(), rng)) {
            ItemStack item = Gear.item(d);
            if (at.getState(false) instanceof Chest chest) {
                chest.getInventory().addItem(item).values().forEach(left -> l.world.dropItem(at.getLocation().add(0.5, 1, 0.5), left));
            } else {
                l.world.dropItem(at.getLocation().add(0.5, 1, 0.5), item);
            }
        }
    }

    /** The lair whose chest this is, if those who guard it are still alive: how many of them. */
    public int guarding(Block chest) {
        for (Lair l : lairs.values()) {
            if (l.awake && l.chest != null && l.world == chest.getWorld()
                    && l.chest[0] == chest.getX() && l.chest[1] == chest.getY() && l.chest[2] == chest.getZ()) {
                return l.crew.size();
            }
        }
        return 0;
    }

    /** Where the nearest lair of some kind is, or is expected to be. Cleared ones don't count. */
    public Optional<Location> nearest(Location from, Predicate<LairKind> what) {
        World world = from.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return Optional.empty();
        }
        Square s = Square.at(from.getBlockX(), from.getBlockZ());
        Location best = null;
        double bestD = Double.MAX_VALUE;
        for (int ring = 0; ring <= 10; ring++) {
            if (best != null && (ring - 1) * LairMap.SQUARE > bestD) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    Square q = new Square(s.x() + dx, s.z() + dz);
                    if (!what.test(LairMap.kind(world.getSeed(), q))) {
                        continue;
                    }
                    Lair l = lairs.get(new Key(world.getName(), q));
                    Spot spot = LairMap.spot(world.getSeed(), q, l == null ? 0 : l.attempt);
                    if (l != null && (l.centre == null && l.attempt >= LairMap.TRIES || System.currentTimeMillis() - l.clearedAt <= EMPTY_MS)) {
                        continue;
                    }
                    Location at = l != null && l.centre != null ? l.at() : new Location(world, spot.x(), from.getY(), spot.z());
                    double d = Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
                    if (d < bestD && wilds.wilderness(at)) {
                        best = at;
                        bestD = d;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** True if the lair at {@code at} has been built, rather than only being expected there. */
    public boolean standing(Location at) {
        Lair l = lairs.get(new Key(at.getWorld().getName(), Square.at(at.getBlockX(), at.getBlockZ())));
        return l != null && l.centre != null;
    }
}
