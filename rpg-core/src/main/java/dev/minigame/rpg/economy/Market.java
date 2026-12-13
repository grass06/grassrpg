package dev.minigame.rpg.economy;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A supply-and-demand market with inflation. Each good has a base price and a dynamic multiplier
 * that rises as players buy and falls as they sell, bounded so prices never run away, and drifts
 * back toward base over time ({@link #decayTick()}) so shocks fade. On top of that sits a global
 * inflation index that creeps up as new money is minted into the economy ({@link #mint}), lifting
 * every price together — so if everyone's flush with coin, bread quietly gets dearer.
 *
 * <p>Pure and deterministic: the buy/sell GUIs, shop NPCs and the money-minting hooks (job payouts,
 * quest rewards) plug into this later. Thread-safe for async market access.
 */
public final class Market {

    public static final double MAX_MULTIPLIER = 4.0;
    public static final double MIN_MULTIPLIER = 0.25;
    private static final double UNIT_ELASTICITY = 0.01;   // each unit traded moves the price ~1%
    private static final double DECAY = 0.05;             // fraction of the gap to base closed per tick
    private static final double INFLATION_BASE = 1_000_000_000.0; // copper minted per ~unit of inflation

    private static final class Good {
        final Money base;
        double multiplier = 1.0;

        Good(Money base) {
            this.base = base;
        }
    }

    private final Map<String, Good> goods = new ConcurrentHashMap<>();
    private volatile double inflationIndex = 1.0;

    public void register(String id, Money basePrice) {
        if (basePrice.isNegative()) {
            throw new IllegalArgumentException("base price must not be negative");
        }
        goods.put(id, new Good(basePrice));
    }

    public Money price(String id) {
        Good g = require(id);
        return Money.ofCopper(Math.round(g.base.copper() * g.multiplier * inflationIndex));
    }

    public double multiplier(String id) {
        return require(id).multiplier;
    }

    public double inflationIndex() {
        return inflationIndex;
    }

    /** Buys {@code quantity} units, returning the total cost at the pre-trade price and raising it. */
    public Money buy(String id, int quantity) {
        requirePositive(quantity);
        Good g = require(id);
        Money total = price(id).times(quantity);
        g.multiplier = clampMultiplier(g.multiplier * (1.0 + UNIT_ELASTICITY * quantity));
        return total;
    }

    /** Sells {@code quantity} units, returning the total payout at the pre-trade price and lowering it. */
    public Money sell(String id, int quantity) {
        requirePositive(quantity);
        Good g = require(id);
        Money total = price(id).times(quantity);
        g.multiplier = clampMultiplier(g.multiplier * (1.0 - UNIT_ELASTICITY * quantity));
        return total;
    }

    /** Relaxes every good's price one step back toward its base (call on a slow timer). */
    public void decayTick() {
        for (Good g : goods.values()) {
            g.multiplier += DECAY * (1.0 - g.multiplier);
        }
    }

    /** Records new money entering the economy, nudging the inflation index (and thus all prices) up. */
    public void mint(Money amount) {
        if (amount.isNegative()) {
            throw new IllegalArgumentException("minted amount must not be negative");
        }
        inflationIndex *= 1.0 + amount.copper() / INFLATION_BASE;
    }

    private Good require(String id) {
        Good g = goods.get(id);
        if (g == null) {
            throw new IllegalArgumentException("no market good called '" + id + "'");
        }
        return g;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
    }

    private static double clampMultiplier(double m) {
        return Math.max(MIN_MULTIPLIER, Math.min(MAX_MULTIPLIER, m));
    }
}
