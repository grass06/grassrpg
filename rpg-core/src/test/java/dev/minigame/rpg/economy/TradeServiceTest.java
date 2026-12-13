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
}
