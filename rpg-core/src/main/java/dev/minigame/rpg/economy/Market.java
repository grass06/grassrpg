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
    public static final double MIN_MULTIPLIER = 0.1;
    private static final double UNIT_ELASTICITY = 0.01;   // each unit traded moves the price ~1%
    private static final double DECAY = 0.05;             // fraction of the gap to base closed per tick
    private static final double SETTLED = 1e-6;           // closer to base than this isn't worth saving
    static final double ROUNDING = 1e-6;          // forgives 49.9999999 for 50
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

    /**
     * The total for trading {@code quantity} units one at a time — each unit moving the price before
     * the next — without changing the market. Buying walks the price up, selling walks it down, so a
     * large order pays (or earns) progressively worse prices instead of one flat rate.
     *
     * <p>Rounding always favours the merchant: a bought unit costs at least a copper, and a sold one
     * counts for its exact value where that is less than the rounded price. Otherwise goods worth about
     * a copper could be had for nothing and sold for something.
     */
    public Money quote(String id, int quantity, boolean buying) {
        return Money.ofCopper((long) (total(id, quantity, buying) + ROUNDING));
    }

    /** {@link #quote} in copper, fractions and all. */
    double total(String id, int quantity, boolean buying) {
        requirePositive(quantity);
        Good g = require(id);
        double m = g.multiplier;
        double total = 0;
        for (int i = 0; i < quantity; i++) {
            // Merchants pay less for what's been sold to them in heaps, but never sell it on for less than it's
            // worth: otherwise what a farm dumps could be bought back cheap and crafted into something dearer.
            double exact = g.base.copper() * (buying ? Math.max(1.0, m) : m) * inflationIndex;
            long rounded = Math.round(exact);
            total += buying ? Math.max(1, rounded) : Math.min(exact, Math.max(1, rounded));
            m = clampMultiplier(m * (buying ? 1.0 + UNIT_ELASTICITY : 1.0 - UNIT_ELASTICITY));
        }
        return total;
    }

    /**
     * The market's mutable state: the price multiplier of each good away from its base price, and the
     * inflation index.
     */
    public record Snapshot(Map<String, Double> multipliers, double inflationIndex) {
        public Snapshot {
            multipliers = Map.copyOf(multipliers);
        }
    }

    public Snapshot snapshot() {
        Map<String, Double> m = new java.util.HashMap<>();
        goods.forEach((id, g) -> {
            if (Math.abs(g.multiplier - 1.0) > SETTLED) { // most of the ~1,500 goods never move
                m.put(id, g.multiplier);
            }
        });
        return new Snapshot(m, inflationIndex);
    }

    /**
     * Restores saved state onto the registered goods. Goods no longer sold are ignored, missing ones
     * keep their base price, and multipliers are clamped in case the bounds changed since the save.
     */
    public void restore(Snapshot snapshot) {
        snapshot.multipliers().forEach((id, mult) -> {
            Good g = goods.get(id);
            if (g != null && Double.isFinite(mult)) {
                g.multiplier = clampMultiplier(mult);
            }
        });
        if (Double.isFinite(snapshot.inflationIndex()) && snapshot.inflationIndex() > 0) {
            inflationIndex = snapshot.inflationIndex();
        }
    }

    /** True if {@code id} is a registered good. */
    public boolean has(String id) {
        return goods.containsKey(id);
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
