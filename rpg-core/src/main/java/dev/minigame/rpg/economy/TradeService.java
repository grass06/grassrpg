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

    /** Percent of the walking market price a shop pays when it buys from a player. */
    public static final int SELL_PERCENT = 80;

    /** What buying {@code quantity} units would cost right now (each unit nudging the price up). */
    public static Money quoteBuy(Market market, String goodId, int quantity) {
        requirePositive(quantity);
        return market.quote(goodId, quantity, true);
    }

    /**
     * What selling {@code quantity} units would pay right now: the walking-down price less the shop's
     * spread. The spread plus per-unit walking means buying and immediately selling back always loses
     * coin, so the market can't be farmed for money.
     */
    public static Money quoteSell(Market market, String goodId, int quantity) {
        requirePositive(quantity);
        return Money.ofCopper(market.quote(goodId, quantity, false).copper() * SELL_PERCENT / 100);
    }

    public static Trade buy(Purse purse, Market market, String goodId, int quantity) {
        Money cost = quoteBuy(market, goodId, quantity);
        purse.withdraw(cost); // throws InsufficientFundsException before the market changes
        for (int i = 0; i < quantity; i++) {
            market.buy(goodId, 1);
        }
        return new Trade(cost, market.price(goodId));
    }

    public static Trade sell(Purse purse, Market market, String goodId, int quantity) {
        Money payout = quoteSell(market, goodId, quantity);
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
