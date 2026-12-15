package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;

import java.util.Objects;
import java.util.Optional;

/**
 * One of a kingdom's cities: its name, where its castle stands (the block at floor level in the
 * middle of the keep) and how far it has grown. Levels are paid for from the kingdom's treasury. The
 * first city is the capital; see {@link Kingdom} for how the others depend on it.
 */
public record City(String name, String world, int x, int y, int z, int level) {

    /** Price of reaching level 2, 3, ... */
    private static final Money[] COSTS = {
            Money.of(0, 0, 25, 0), Money.of(0, 1, 0, 0), Money.of(0, 3, 0, 0), Money.of(0, 10, 0, 0)};

    public static final int MAX_LEVEL = COSTS.length + 1;

    /** Price of founding a city after the capital, which is free. */
    public static final Money FOUNDING_COST = Money.of(0, 0, 50, 0);

    /** Blocks between city centres, so two fully grown cities never run into each other. */
    public static final int MIN_DISTANCE = 64;

    public City {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(world, "world");
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("city level must be 1-" + MAX_LEVEL + ": " + level);
        }
    }

    public static City founded(String name, String world, int x, int y, int z) {
        return new City(name, world, x, y, z, 1);
    }

    /** What the next level costs; empty once fully grown. */
    public Optional<Money> nextCost() {
        return level >= MAX_LEVEL ? Optional.empty() : Optional.of(COSTS[level - 1]);
    }

    public City expanded() {
        if (level >= MAX_LEVEL) {
            throw new IllegalStateException(name + " is already fully grown");
        }
        return new City(name, world, x, y, z, level + 1);
    }

    /** True if a city centred on this spot would crowd this one. */
    public boolean crowds(String otherWorld, int otherX, int otherZ) {
        return world.equals(otherWorld)
                && Math.abs(x - otherX) < MIN_DISTANCE && Math.abs(z - otherZ) < MIN_DISTANCE;
    }
}
