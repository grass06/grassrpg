package dev.minigame.rpg.reputation;

import dev.minigame.rpg.economy.Market;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.economy.TradeService;
import dev.minigame.rpg.economy.TradeTerms;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MerchantTermsTest {

    @Test
    void hatedPlayersAreRefused() {
        assertTrue(MerchantTerms.forTier(ReputationTier.HATED).isEmpty());
    }

    @Test
    void neutralIsTheStandardDeal() {
        assertEquals(Optional.of(TradeTerms.STANDARD), MerchantTerms.forTier(ReputationTier.NEUTRAL));
    }

    @Test
    void betterStandingMeansCheaperBuysAndBetterSells() {
        TradeTerms prev = null;
        for (ReputationTier tier : ReputationTier.values()) {
            TradeTerms t = MerchantTerms.forTier(tier).orElse(null);
            if (t == null) {
                continue;
            }
            if (prev != null) {
                assertTrue(t.buyPercent() < prev.buyPercent(), tier + " buys cheaper");
                assertTrue(t.sellPercent() > prev.sellPercent(), tier + " sells dearer");
            }
            prev = t;
        }
    }

    @Test
    void noTierCanFarmMoneyByRoundTripping() {
        for (ReputationTier tier : ReputationTier.values()) {
            TradeTerms terms = MerchantTerms.forTier(tier).orElse(null);
            if (terms == null) {
                continue;
            }
            for (int n : new int[] {1, 8, 64, 300}) {
                Market m = new Market();
                m.register("bread", Money.ofCopper(10));
                Purse purse = new Purse(Money.of(10, 0, 0, 0));
                Money start = purse.balance();
                TradeService.buy(purse, m, "bread", n, terms);
                TradeService.sell(purse, m, "bread", n, terms);
                assertTrue(purse.balance().compareTo(start) < 0, tier + " x" + n + " must lose coin");
            }
        }
    }

    @Test
    void goodwillAccruesFromTradeValueIncludingSmallTrades() {
        Goodwill g = new Goodwill(50);
        int points = 0;
        for (int i = 0; i < 10; i++) {
            points += g.record(java.util.UUID.nameUUIDFromBytes(new byte[] {1}), Money.ofCopper(10));
        }
        assertEquals(2, points, "100c of trade at 50c/point = 2 points, even in 10c pieces");
    }

    @Test
    void goodwillIsPerPlayer() {
        Goodwill g = new Goodwill(50);
        java.util.UUID a = java.util.UUID.randomUUID();
        java.util.UUID b = java.util.UUID.randomUUID();
        assertEquals(0, g.record(a, Money.ofCopper(40)));
        assertEquals(0, g.record(b, Money.ofCopper(40)));
        assertEquals(1, g.record(a, Money.ofCopper(10)));
    }
}
