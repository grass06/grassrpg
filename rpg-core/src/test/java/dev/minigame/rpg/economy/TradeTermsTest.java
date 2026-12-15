package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TradeTermsTest {

    @Test
    void sellMustStayBelowBuySoTheHouseAlwaysHasAnEdge() {
        assertThrows(IllegalArgumentException.class, () -> new TradeTerms(90, 90));
        assertThrows(IllegalArgumentException.class, () -> new TradeTerms(80, 85));
        assertThrows(IllegalArgumentException.class, () -> new TradeTerms(0, -1));
    }

    @Test
    void termsScaleQuotes() {
        Market m = new Market();
        m.register("sword", Money.ofCopper(1000));
        TradeTerms friendly = new TradeTerms(90, 85);
        assertEquals(Money.ofCopper(900), TradeService.quoteBuy(m, "sword", 1, friendly));
        assertEquals(Money.ofCopper(850), TradeService.quoteSell(m, "sword", 1, friendly));
    }

    @Test
    void buyRoundsUpSellRoundsDown() {
        Market m = new Market();
        m.register("stick", Money.ofCopper(1));
        TradeTerms t = new TradeTerms(95, 83);
        assertEquals(Money.ofCopper(1), TradeService.quoteBuy(m, "stick", 1, t), "0.95c rounds up");
        assertEquals(Money.ZERO, t.payout(Money.ofCopper(1)), "0.83c rounds down");
        assertEquals(Money.ofCopper(1), TradeService.quoteSell(m, "stick", 1, t), "but a sale always pays something");
        assertEquals(Money.ofCopper(1), TradeService.quoteSell(m, "stick", 2, t), "1.66c rounds down");
    }
}
