package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {

    @Test
    void denominationRatiosMatchTheBrief() {
        assertEquals(1L, Denomination.COPPER.inCopper());
        assertEquals(100L, Denomination.SILVER.inCopper());
        assertEquals(10_000L, Denomination.GOLD.inCopper());
        assertEquals(1_000_000L, Denomination.PLATINUM.inCopper());
    }

    @Test
    void ofCoinsSumsToCopper() {
        // 1 platinum + 2 gold + 3 silver + 4 copper
        Money m = Money.of(1, 2, 3, 4);
        assertEquals(1_000_000L + 20_000L + 300L + 4L, m.copper());
    }

    @Test
    void ofCopperAndZero() {
        assertEquals(0L, Money.ZERO.copper());
        assertTrue(Money.ZERO.isZero());
        assertEquals(50L, Money.ofCopper(50).copper());
    }

    @Test
    void arithmeticIsExact() {
        Money a = Money.ofCopper(150);
        Money b = Money.ofCopper(60);
        assertEquals(210L, a.plus(b).copper());
        assertEquals(90L, a.minus(b).copper());
        assertEquals(450L, a.times(3).copper());
    }

    @Test
    void minusCanGoNegativeAndIsFlagged() {
        Money r = Money.ofCopper(10).minus(Money.ofCopper(25));
        assertEquals(-15L, r.copper());
        assertTrue(r.isNegative());
    }

    @Test
    void comparisonAndEquality() {
        assertTrue(Money.ofCopper(100).compareTo(Money.ofCopper(99)) > 0);
        assertEquals(0, Money.ofCopper(100).compareTo(Money.of(0, 0, 1, 0)));
        assertEquals(Money.ofCopper(10_000), Money.of(0, 1, 0, 0));
        assertEquals(Money.ofCopper(10_000).hashCode(), Money.of(0, 1, 0, 0).hashCode());
    }

    @Test
    void breakdownIsGreedyHighToLow() {
        Money m = Money.of(1, 2, 3, 4); // 1pt 2g 3s 4c
        Map<Denomination, Long> b = m.breakdown();
        assertEquals(1L, b.get(Denomination.PLATINUM));
        assertEquals(2L, b.get(Denomination.GOLD));
        assertEquals(3L, b.get(Denomination.SILVER));
        assertEquals(4L, b.get(Denomination.COPPER));
    }

    @Test
    void breakdownOmitsZeroDenominations() {
        Money m = Money.of(0, 1, 0, 5); // 1g 5c, no silver/platinum
        Map<Denomination, Long> b = m.breakdown();
        assertFalse(b.containsKey(Denomination.PLATINUM));
        assertEquals(1L, b.get(Denomination.GOLD));
        assertFalse(b.containsKey(Denomination.SILVER));
        assertEquals(5L, b.get(Denomination.COPPER));
    }

    @Test
    void toStringFormatsHighToLow() {
        assertEquals("1pt 2g 3s 4c", Money.of(1, 2, 3, 4).toString());
        assertEquals("1g 5c", Money.of(0, 1, 0, 5).toString());
        assertEquals("0c", Money.ZERO.toString());
        assertEquals("-15c", Money.ofCopper(-15).toString());
    }

    @Test
    void parseRoundTripsAndIsLenient() {
        assertEquals(Money.of(1, 2, 3, 4), Money.parse("1pt 2g 3s 4c"));
        assertEquals(Money.of(0, 1, 20, 0), Money.parse("1g20s"));       // no spaces
        assertEquals(Money.ofCopper(5), Money.parse("5C"));              // case-insensitive
        assertEquals(Money.of(0, 1, 2, 3), Money.parse("  1g  2s 3c ")); // extra spaces
    }

    @Test
    void parseRejectsGarbage() {
        assertThrows(IllegalArgumentException.class, () -> Money.parse("potato"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("10x"));
        assertThrows(IllegalArgumentException.class, () -> Money.parse(""));
    }

    @Test
    void overflowIsCheckedNotSilent() {
        assertThrows(ArithmeticException.class, () -> Money.ofCopper(Long.MAX_VALUE).plus(Money.ofCopper(1)));
        assertThrows(ArithmeticException.class, () -> Money.ofCopper(Long.MAX_VALUE).times(2));
    }
}
