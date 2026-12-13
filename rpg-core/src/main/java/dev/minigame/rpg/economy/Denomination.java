package dev.minigame.rpg.economy;

import java.util.List;

/**
 * The four coin tiers. Each step is worth 100× the one below, per the design:
 * copper → silver → gold → platinum. All money is ultimately counted in copper
 * (see {@link Money}); these values are the conversion factors.
 */
public enum Denomination {
    COPPER("c", 1L),
    SILVER("s", 100L),
    GOLD("g", 10_000L),
    PLATINUM("pt", 1_000_000L);

    private final String symbol;
    private final long copper;

    Denomination(String symbol, long copper) {
        this.symbol = symbol;
        this.copper = copper;
    }

    /** Short suffix used when formatting and parsing (e.g. "g" for gold). */
    public String symbol() {
        return symbol;
    }

    /** How many copper one coin of this denomination is worth. */
    public long inCopper() {
        return copper;
    }

    /** Denominations from most to least valuable — the order used for greedy breakdowns. */
    public static List<Denomination> highToLow() {
        return List.of(PLATINUM, GOLD, SILVER, COPPER);
    }
}
