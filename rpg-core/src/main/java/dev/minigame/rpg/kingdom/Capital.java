package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;

import java.util.Objects;
import java.util.Optional;

/**
 * A kingdom's one capital: where its castle stands (the block at floor level in the middle of the
 * keep) and how far it has grown. Each level is paid for from the kingdom's treasury.
 */
public record Capital(String world, int x, int y, int z, int level) {

    /** Price of reaching level 2, 3, ... */
    private static final Money[] COSTS = {
            Money.of(0, 0, 25, 0), Money.of(0, 1, 0, 0), Money.of(0, 3, 0, 0), Money.of(0, 10, 0, 0)};

    public static final int MAX_LEVEL = COSTS.length + 1;

    public Capital {
        Objects.requireNonNull(world, "world");
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("capital level must be 1-" + MAX_LEVEL + ": " + level);
        }
    }

    public static Capital founded(String world, int x, int y, int z) {
        return new Capital(world, x, y, z, 1);
    }

    /** What the next level costs; empty once fully grown. */
    public Optional<Money> nextCost() {
        return level >= MAX_LEVEL ? Optional.empty() : Optional.of(COSTS[level - 1]);
    }

    public Capital expanded() {
        if (level >= MAX_LEVEL) {
            throw new IllegalStateException("the capital is already fully grown");
        }
        return new Capital(world, x, y, z, level + 1);
    }
}
