package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * One of a kingdom's cities: its name, where its castle stands (the block at floor level in the
 * middle of the keep) and how far it has grown. Levels are paid for from the kingdom's treasury. The
 * first city is the capital; see {@link Kingdom} for how the others depend on it.
 *
 * @param oldCastle size (1-5) of a castle from before cities had streets and houses, 0 for any other
 * @param districts how many rings of buildings lie outside the inner one; 1 for what players build
 * @param plan      how its plots were dealt out: 0 for cities laid out before each outer district started
 *                  at a different building, so that they keep matching what was built; {@link #PLAN} otherwise
 * @param built     the parts of the city that stand, by their number in its layout, with the height
 *                  of their floor. A part is only ever built once, even if players tear it down
 */
public record City(String name, String world, int x, int y, int z, int level, int oldCastle, int districts, int plan,
                   Map<Integer, Integer> built) {

    /** How plots are dealt out in cities laid out now. */
    public static final int PLAN = 1;

    /** Price of reaching level 2, 3, ... */
    private static final Money[] COSTS = {
            Money.of(0, 0, 25, 0), Money.of(0, 1, 0, 0), Money.of(0, 3, 0, 0), Money.of(0, 10, 0, 0)};

    public static final int MAX_LEVEL = COSTS.length + 1;

    /** Price of founding a city after the capital, which is free. */
    public static final Money FOUNDING_COST = Money.of(0, 0, 50, 0);

    /** Blocks between city centres, so two fully grown cities never run into each other. */
    public static final int MIN_DISTANCE = 96;

    public City {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(world, "world");
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("city level must be 1-" + MAX_LEVEL + ": " + level);
        }
        built = Map.copyOf(built);
    }

    public City(String name, String world, int x, int y, int z, int level, int oldCastle, Map<Integer, Integer> built) {
        this(name, world, x, y, z, level, oldCastle, 1, built);
    }

    /** A city laid out now. */
    public City(String name, String world, int x, int y, int z, int level, int oldCastle, int districts, Map<Integer, Integer> built) {
        this(name, world, x, y, z, level, oldCastle, districts, PLAN, built);
    }

    public static City founded(String name, String world, int x, int y, int z) {
        return new City(name, world, x, y, z, 1, 0, Map.of());
    }

    /** What the next level costs; empty once fully grown. */
    public Optional<Money> nextCost() {
        return level >= MAX_LEVEL ? Optional.empty() : Optional.of(COSTS[level - 1]);
    }

    public City expanded() {
        if (level >= MAX_LEVEL) {
            throw new IllegalStateException(name + " is already fully grown");
        }
        return new City(name, world, x, y, z, level + 1, oldCastle, districts, plan, built);
    }

    /** {@link #oldCastle} and {@link #built} as text for storage, e.g. {@code 0;3:64,4:65}. */
    public String layoutText() {
        return oldCastle + ";" + built.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(","))
                + (districts > 1 || plan > 0 ? ";" + districts : "") + (plan > 0 ? ";" + plan : "");
    }

    /**
     * Reads a stored city. One without {@code layoutText} dates from when a city was only a castle,
     * which grew with the city's level.
     */
    public static City stored(String name, String world, int x, int y, int z, int level, String layoutText) {
        int at = Math.max(1, Math.min(MAX_LEVEL, level));
        if (layoutText == null) {
            return new City(name, world, x, y, z, at, at, 1, 0, Map.of());
        }
        String[] halves = layoutText.split(";");
        Map<Integer, Integer> built = new HashMap<>();
        for (String part : halves.length < 2 ? new String[0] : halves[1].split(",")) {
            if (!part.isEmpty()) {
                String[] idAndY = part.split(":");
                built.put(Integer.parseInt(idAndY[0]), Integer.parseInt(idAndY[1]));
            }
        }
        return new City(name, world, x, y, z, at, Integer.parseInt(halves[0]),
                halves.length > 2 ? Integer.parseInt(halves[2]) : 1, halves.length > 3 ? Integer.parseInt(halves[3]) : 0, built);
    }

    /** This city with one more part standing. */
    public City with(int part, int floorY) {
        Map<Integer, Integer> more = new HashMap<>(built);
        more.put(part, floorY);
        return new City(name, world, x, y, z, level, oldCastle, districts, plan, more);
    }

    /** True if a city centred on this spot would crowd this one. */
    public boolean crowds(String otherWorld, int otherX, int otherZ) {
        return world.equals(otherWorld)
                && Math.abs(x - otherX) < MIN_DISTANCE && Math.abs(z - otherZ) < MIN_DISTANCE;
    }
}
