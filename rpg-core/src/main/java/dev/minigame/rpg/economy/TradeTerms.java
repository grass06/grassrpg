package dev.minigame.rpg.economy;

/**
 * The deal a merchant offers one customer, as percentages of the walking market price: what they
 * charge when the player buys and what they pay when the player sells. The selling percentage must
 * stay below the buying one. That spread is what stops buying and immediately selling back from
 * ever making money, whatever the customer's standing.
 */
public record TradeTerms(int buyPercent, int sellPercent) {

    /** What a merchant offers a stranger. */
    public static final TradeTerms STANDARD = new TradeTerms(100, 80);

    public TradeTerms {
        if (sellPercent < 0 || buyPercent <= 0) {
            throw new IllegalArgumentException("percentages must be positive");
        }
        if (sellPercent >= buyPercent) {
            throw new IllegalArgumentException("sell (" + sellPercent + "%) must be below buy ("
                    + buyPercent + "%)");
        }
    }

    /** The price to the player for {@code marketTotal}, rounded up (the merchant never undercharges). */
    public Money charge(Money marketTotal) {
        return Money.ofCopper((marketTotal.copper() * buyPercent + 99) / 100);
    }

    /** The payout to the player for {@code marketTotal}, rounded down. */
    public Money payout(Money marketTotal) {
        return Money.ofCopper(marketTotal.copper() * sellPercent / 100);
    }
}
