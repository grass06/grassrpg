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

    public static Trade buy(Purse purse, Market market, String goodId, int quantity) {
        requirePositive(quantity);
        Money cost = market.price(goodId).times(quantity);
        purse.withdraw(cost); // throws InsufficientFundsException before the market changes
        market.buy(goodId, quantity);
        return new Trade(cost, market.price(goodId));
    }

    public static Trade sell(Purse purse, Market market, String goodId, int quantity) {
        requirePositive(quantity);
        Money payout = market.price(goodId).times(quantity);
        purse.deposit(payout);
        market.sell(goodId, quantity);
        market.mint(payout); // new coin entering circulation
        return new Trade(payout, market.price(goodId));
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
    }
}
