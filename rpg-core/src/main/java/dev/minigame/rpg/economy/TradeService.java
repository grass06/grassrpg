package dev.minigame.rpg.economy;

/**
 * Buys and sells goods for a player against a {@link Market}, moving coin in and out of their
 * {@link Purse}. Buying charges the current price and nudges it up (demand); selling pays out, nudges
 * it down (supply) and mints the payout into the economy, so trade volume gradually feeds inflation.
 * Transactions are atomic: a buy the player can't afford throws before the market is touched.
 */
public final class TradeService {

    private TradeService() {
    }

    /** The money moved and the good's new unit price after the trade. */
    public record Trade(Money amount, Money newUnitPrice) {
    }

    /** Percent of the walking market price a shop pays a stranger when it buys from them. */
    public static final int SELL_PERCENT = TradeTerms.STANDARD.sellPercent();

    /** What buying {@code quantity} units would cost a stranger right now. */
    public static Money quoteBuy(Market market, String goodId, int quantity) {
        return quoteBuy(market, goodId, quantity, TradeTerms.STANDARD);
    }

    /** What selling {@code quantity} units would pay a stranger right now. */
    public static Money quoteSell(Market market, String goodId, int quantity) {
        return quoteSell(market, goodId, quantity, TradeTerms.STANDARD);
    }

    /** What buying {@code quantity} units would cost under {@code terms} (each unit nudging the price up). */
    public static Money quoteBuy(Market market, String goodId, int quantity, TradeTerms terms) {
        requirePositive(quantity);
        return terms.charge(market.quote(goodId, quantity, true));
    }

    /**
     * What selling {@code quantity} units would pay under {@code terms}: the walking-down price less
     * the merchant's spread. Because the spread always favours the merchant and prices walk with each
     * unit, buying and immediately selling back always loses coin, so the market can't be farmed.
     */
    public static Money quoteSell(Market market, String goodId, int quantity, TradeTerms terms) {
        return quoteSell(market, goodId, quantity, terms, 1.0);
    }

    /**
     * As {@link #quoteSell(Market, String, int, TradeTerms)}, for goods in {@code condition} (1 = new,
     * 0 = about to break). Any sale pays at least one copper, so nothing is ever unsellable.
     */
    public static Money quoteSell(Market market, String goodId, int quantity, TradeTerms terms, double condition) {
        requirePositive(quantity);
        if (!(condition >= 0.0 && condition <= 1.0)) {
            throw new IllegalArgumentException("condition must be between 0 and 1: " + condition);
        }
        return Money.ofCopper(Math.max(1, worth(market, goodId, quantity, terms, condition)));
    }

    /**
     * How few units a merchant takes at once: as many as it takes to be worth a whole copper, or all
     * {@code available} if even those aren't. Things worth less than that would otherwise earn more one
     * by one than together, since any sale pays at least a copper.
     */
    public static int smallestSale(Market market, String goodId, int available, TradeTerms terms, double condition) {
        requirePositive(available);
        for (int n = 1; n < available; n++) {
            if (worth(market, goodId, n, terms, condition) >= 1) {
                return n;
            }
        }
        return available;
    }

    private static long worth(Market market, String goodId, int quantity, TradeTerms terms, double condition) {
        return (long) (market.total(goodId, quantity, false) * terms.sellPercent() / 100 * condition + Market.ROUNDING);
    }

    public static Trade buy(Purse purse, Market market, String goodId, int quantity) {
        return buy(purse, market, goodId, quantity, TradeTerms.STANDARD);
    }

    public static Trade sell(Purse purse, Market market, String goodId, int quantity) {
        return sell(purse, market, goodId, quantity, TradeTerms.STANDARD);
    }

    public static Trade buy(Purse purse, Market market, String goodId, int quantity, TradeTerms terms) {
        Money cost = quoteBuy(market, goodId, quantity, terms);
        purse.withdraw(cost); // throws InsufficientFundsException before the market changes
        for (int i = 0; i < quantity; i++) {
            market.buy(goodId, 1);
        }
        return new Trade(cost, market.price(goodId));
    }

    public static Trade sell(Purse purse, Market market, String goodId, int quantity, TradeTerms terms) {
        return sell(purse, market, goodId, quantity, terms, 1.0);
    }

    public static Trade sell(Purse purse, Market market, String goodId, int quantity, TradeTerms terms,
                             double condition) {
        Money payout = quoteSell(market, goodId, quantity, terms, condition);
        purse.deposit(payout);
        for (int i = 0; i < quantity; i++) {
            market.sell(goodId, 1);
        }
        market.mint(payout); // new coin entering circulation
        return new Trade(payout, market.price(goodId));
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
    }
}
