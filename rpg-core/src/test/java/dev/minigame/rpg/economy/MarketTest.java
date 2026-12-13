package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarketTest {

    private Market market() {
        Market m = new Market();
        m.register("bread", Money.ofCopper(5)); // 5 copper a loaf, per the brief
        return m;
    }

    @Test
    void priceStartsAtBase() {
        assertEquals(Money.ofCopper(5), market().price("bread"));
    }

    @Test
    void buyingPushesThePriceUp() {
        Market m = market();
        long before = m.price("bread").copper();
        m.buy("bread", 100);
        assertTrue(m.price("bread").copper() > before, "heavy buying should raise the price");
    }

    @Test
    void sellingPushesThePriceDown() {
        Market m = market();
        m.buy("bread", 50); // raise it first so there's room to fall
        long high = m.price("bread").copper();
        m.sell("bread", 100);
        assertTrue(m.price("bread").copper() < high, "heavy selling should lower the price");
    }

    @Test
    void priceIsBoundedNoMatterHowMuchIsBoughtOrSold() {
        Market m = market();
        for (int i = 0; i < 100; i++) {
            m.buy("bread", 1000);
        }
        assertTrue(m.multiplier("bread") <= Market.MAX_MULTIPLIER + 1e-9);
        for (int i = 0; i < 1000; i++) {
            m.sell("bread", 1000);
        }
        assertTrue(m.multiplier("bread") >= Market.MIN_MULTIPLIER - 1e-9);
    }

    @Test
    void pricesDriftBackTowardBaseOverTime() {
        Market m = market();
        m.buy("bread", 200);
        double spiked = m.multiplier("bread");
        for (int i = 0; i < 50; i++) {
            m.decayTick();
        }
        double settled = m.multiplier("bread");
        assertTrue(settled < spiked, "price should relax after the buying stops");
        assertTrue(Math.abs(settled - 1.0) < Math.abs(spiked - 1.0), "and head back toward base");
    }

    @Test
    void mintingMoneyCausesInflationAcrossAllPrices() {
        Market m = market();
        m.register("sword", Money.ofCopper(1000));
        long breadBefore = m.price("bread").copper();
        long swordBefore = m.price("sword").copper();

        m.mint(Money.of(0, 100, 0, 0)); // inject 100 gold into the economy

        assertTrue(m.inflationIndex() > 1.0, "minting should raise the inflation index");
        assertTrue(m.price("bread").copper() >= breadBefore);
        assertTrue(m.price("sword").copper() > swordBefore, "inflation lifts every price");
    }

    @Test
    void unknownGoodIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> market().price("diamond"));
        assertThrows(IllegalArgumentException.class, () -> market().buy("diamond", 1));
    }

    @Test
    void quantityMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> market().buy("bread", 0));
        assertThrows(IllegalArgumentException.class, () -> market().sell("bread", -1));
    }
}
