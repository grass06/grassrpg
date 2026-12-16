package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Goods worth a copper or less, where rounding could turn into free money. */
class TinyPricesTest {

    private static final TradeTerms[] DEALS = {new TradeTerms(125, 65), TradeTerms.STANDARD, new TradeTerms(96, 82),
            new TradeTerms(93, 84), new TradeTerms(90, 86)};

    private static Market market(long base, double multiplier) {
        Market m = new Market();
        m.register("x", Money.ofCopper(base));
        m.restore(new Market.Snapshot(java.util.Map.of("x", multiplier), 1.0));
        return m;
    }

    @Test
    void nothingIsEverFree() {
        for (int n : new int[] {1, 8}) {
            long cost = TradeService.quoteBuy(market(1, 0.25), "x", n, new TradeTerms(90, 86)).copper();
            assertTrue(cost >= n * 0.9, n + " glutted sticks cost " + cost);
        }
    }

    @Test
    void buyingAndSellingStraightBackNeverProfitsAtAnyPrice() {
        for (long base = 1; base <= 60; base++) {
            for (double mult = 0.25; mult <= 4; mult += 0.037) {
                for (TradeTerms deal : DEALS) {
                    for (int n : new int[] {1, 2, 8, 64}) {
                        Market m = market(base, mult);
                        Purse purse = new Purse(Money.ofCopper(1_000_000));
                        TradeService.buy(purse, m, "x", n, deal);
                        int left = n;
                        while (left > 0) { // the dearest way: as few at a time as the merchant takes
                            int lot = TradeService.smallestSale(m, "x", left, deal, 1.0);
                            TradeService.sell(purse, m, "x", lot, deal);
                            left -= lot;
                        }
                        assertTrue(purse.balance().copper() <= 1_000_000, n + " at " + base + " x" + mult + " " + deal
                                + " made " + (purse.balance().copper() - 1_000_000));
                    }
                }
            }
        }
    }

    @Test
    void sellingInDribsPaysNoMoreThanSellingTheLot() {
        for (double mult : new double[] {1, 0.6, 0.25}) {
            Purse dribs = new Purse();
            Market m = market(1, mult);
            for (int left = 64; left > 0; ) {
                int lot = TradeService.smallestSale(m, "x", left, TradeTerms.STANDARD, 1.0);
                TradeService.sell(dribs, m, "x", lot, TradeTerms.STANDARD);
                left -= lot;
            }
            long lot = TradeService.quoteSell(market(1, mult), "x", 64).copper();
            assertTrue(dribs.balance().copper() <= lot + 1, "dribs " + dribs.balance() + " lot " + lot + " at " + mult);
        }
    }

    @Test
    void aLoneCheapItemStillSells() {
        assertEquals(1, TradeService.smallestSale(market(1, 0.25), "x", 1, TradeTerms.STANDARD, 1.0));
        assertEquals(1, TradeService.quoteSell(market(1, 0.25), "x", 1).copper());
        assertEquals(1, TradeService.smallestSale(market(40, 1), "x", 64, TradeTerms.STANDARD, 1.0), "iron goes one at a time");
        assertEquals(2, TradeService.smallestSale(market(1, 1), "x", 64, TradeTerms.STANDARD, 1.0), "two sticks for a copper");
    }
}
