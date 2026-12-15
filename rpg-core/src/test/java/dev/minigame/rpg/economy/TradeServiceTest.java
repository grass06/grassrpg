package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TradeServiceTest {

    private Market marketWithBread() {
        Market m = new Market();
        m.register("bread", Money.ofCopper(5));
        return m;
    }

    @Test
    void buyingChargesTheCurrentPriceAndDeliversChangeToTheMarket() {
        Market m = marketWithBread();
        Purse purse = new Purse(Money.ofCopper(100));
        TradeService.Trade t = TradeService.buy(purse, m, "bread", 10);

        assertEquals(Money.ofCopper(50), t.amount(), "10 loaves at 5c");
        assertEquals(Money.ofCopper(50), purse.balance(), "100 - 50");
        assertTrue(m.price("bread").copper() > 5, "buying raised the price");
    }

    @Test
    void buyingYouCannotAffordChangesNothing() {
        Market m = marketWithBread();
        Purse purse = new Purse(Money.ofCopper(20));
        double priceBefore = m.multiplier("bread");

        assertThrows(InsufficientFundsException.class, () -> TradeService.buy(purse, m, "bread", 10));
        assertEquals(Money.ofCopper(20), purse.balance(), "purse untouched on failure");
        assertEquals(priceBefore, m.multiplier("bread"), 1e-9, "market untouched on failure");
    }

    @Test
    void sellingPaysOutLowersPriceAndFeedsInflation() {
        Market m = marketWithBread();
        m.buy("bread", 50); // raise the price first so selling has somewhere to go
        double priceMultBefore = m.multiplier("bread");
        double inflationBefore = m.inflationIndex();

        Purse purse = new Purse();
        TradeService.Trade t = TradeService.sell(purse, m, "bread", 20);

        assertTrue(t.amount().copper() > 0);
        assertEquals(t.amount(), purse.balance(), "payout landed in the purse");
        assertTrue(m.multiplier("bread") < priceMultBefore, "selling lowered the price");
        assertTrue(m.inflationIndex() > inflationBefore, "the payout minted money -> inflation");
    }

    @Test
    void repeatedBuyingGetsMoreExpensiveEachTime() {
        Market m = marketWithBread();
        Purse purse = new Purse(Money.of(0, 1, 0, 0)); // 1 gold = 10,000c, plenty
        Money first = TradeService.buy(purse, m, "bread", 20).amount();
        Money second = TradeService.buy(purse, m, "bread", 20).amount();
        assertTrue(second.copper() > first.copper(), "the second batch costs more");
    }

    @Test
    void quantityMustBePositive() {
        Market m = marketWithBread();
        Purse purse = new Purse(Money.ofCopper(100));
        assertThrows(IllegalArgumentException.class, () -> TradeService.buy(purse, m, "bread", 0));
        assertThrows(IllegalArgumentException.class, () -> TradeService.sell(purse, m, "bread", -3));
    }

    @Test
    void buyingThenSellingBackNeverProfits() {
        for (int n : new int[] {1, 10, 25, 50, 64, 200}) {
            Market m = marketWithBread();
            Purse purse = new Purse(Money.of(10, 0, 0, 0));
            Money start = purse.balance();
            TradeService.buy(purse, m, "bread", n);
            TradeService.sell(purse, m, "bread", n);
            assertTrue(purse.balance().compareTo(start) < 0,
                    "round-tripping " + n + " loaves must lose money, not make it");
        }
    }

    @Test
    void sellingPaysLessThanBuyingAtTheSamePrice() {
        Market m = marketWithBread();
        m.register("sword", Money.ofCopper(1000));
        assertEquals(Money.ofCopper(1000), TradeService.quoteBuy(m, "sword", 1));
        assertEquals(Money.ofCopper(800), TradeService.quoteSell(m, "sword", 1));
    }

    @Test
    void quotesMatchWhatTheTradeActuallyMoves() {
        Market m = marketWithBread();
        Money quoted = TradeService.quoteBuy(m, "bread", 30);
        Purse purse = new Purse(Money.ofCopper(10_000));
        assertEquals(quoted, TradeService.buy(purse, m, "bread", 30).amount());
        Money quotedSell = TradeService.quoteSell(m, "bread", 30);
        assertEquals(quotedSell, TradeService.sell(new Purse(), m, "bread", 30).amount());
    }

    @Test
    void anythingSoldPaysAtLeastOneCopper() {
        Market m = new Market();
        m.register("dirt", Money.ofCopper(1));
        Purse purse = new Purse();
        for (int i = 0; i < 300; i++) {
            TradeService.sell(purse, m, "dirt", 1); // drive the price to its floor
        }
        assertEquals(Money.ofCopper(1), TradeService.quoteSell(m, "dirt", 1));
        assertEquals(Money.ofCopper(300), purse.balance());
    }

    @Test
    void wornItemsPayInProportionToTheirCondition() {
        Market m = new Market();
        m.register("sword", Money.ofCopper(1000));
        assertEquals(Money.ofCopper(400), TradeService.quoteSell(m, "sword", 1, TradeTerms.STANDARD, 0.5));
        assertEquals(Money.ofCopper(1), TradeService.quoteSell(m, "sword", 1, TradeTerms.STANDARD, 0.0));
        Purse purse = new Purse();
        assertEquals(Money.ofCopper(400), TradeService.sell(purse, m, "sword", 1, TradeTerms.STANDARD, 0.5).amount());
        assertEquals(Money.ofCopper(400), purse.balance());
        assertThrows(IllegalArgumentException.class,
                () -> TradeService.quoteSell(m, "sword", 1, TradeTerms.STANDARD, 1.5));
    }
}
