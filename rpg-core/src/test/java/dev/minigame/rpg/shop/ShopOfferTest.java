package dev.minigame.rpg.shop;

import dev.minigame.rpg.economy.Money;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShopOfferTest {

    @Test
    void signsSayWhetherTheyBuyOrSell() {
        assertEquals(ShopOffer.Mode.SELL, ShopOffer.tag("[Shop]"));
        assertEquals(ShopOffer.Mode.SELL, ShopOffer.tag(" [sell] "));
        assertEquals(ShopOffer.Mode.BUY, ShopOffer.tag("[BUY]"));
        assertNull(ShopOffer.tag("Welcome home"));
        assertNull(ShopOffer.tag(null));
    }

    @Test
    void pricesReadTheWayPeopleWriteThem() {
        assertOffer(1, "5s", "5s");
        assertOffer(1, "1g 20s", "1g20s");
        assertOffer(1, "30c each", "30c");
        assertOffer(16, "16 for 5s", "5s");
        assertOffer(16, "5s for 16", "5s");
        assertOffer(16, "5s / 16", "5s");
        assertOffer(64, "64x 1g", "1g");
        assertEquals("16 for 5s", ShopOffer.parse(ShopOffer.Mode.SELL, "16 for 5s").priceText());
        assertEquals("2s 50c each", ShopOffer.parse(ShopOffer.Mode.BUY, "2s50c").priceText());
    }

    @Test
    void nonsenseIsTurnedAwayWithAHint() {
        for (String bad : new String[] {"", "5", "free", "0s", "65 for 1s", "0 for 1s", "1000pt", "99999999999 for 1s"}) {
            var e = assertThrows(IllegalArgumentException.class, () -> ShopOffer.parse(ShopOffer.Mode.SELL, bad), bad);
            assertEquals(false, e.getMessage().isBlank());
        }
    }

    @Test
    void theMarketTakesAFeeFromEachSale() {
        assertEquals(Money.parse("5c"), ShopOffer.fee(Money.parse("1s")));
        assertEquals(Money.ZERO, ShopOffer.fee(Money.parse("19c")), "too small a sale pays nothing");
        assertEquals(Money.parse("3s"), ShopOffer.parse(ShopOffer.Mode.SELL, "1s 50c").cost(2));
    }

    @Test
    void tillsKeepWhatTheyHoldAcrossARestart() {
        Tills tills = new Tills();
        UUID ana = UUID.randomUUID();
        tills.of(ana).deposit(Money.parse("2s"));
        tills.of(UUID.randomUUID()); // an empty till isn't worth saving
        Map<UUID, Long> saved = tills.snapshot();
        assertEquals(Map.of(ana, 200L), saved);
        Tills again = new Tills();
        again.restore(saved);
        assertEquals(Money.parse("2s"), again.balance(ana));
        assertEquals(Money.ZERO, again.balance(UUID.randomUUID()));
    }

    private static void assertOffer(int lot, String text, String price) {
        ShopOffer offer = ShopOffer.parse(ShopOffer.Mode.SELL, text);
        assertEquals(lot, offer.lot(), text);
        assertEquals(Money.parse(price), offer.price(), text);
    }
}
