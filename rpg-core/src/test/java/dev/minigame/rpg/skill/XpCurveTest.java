package dev.minigame.rpg.skill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XpCurveTest {

    private final XpCurve curve = new StandardXpCurve(); // default 100 levels

    @Test
    void levelOneNeedsNoXp() {
        assertEquals(0L, curve.totalXpForLevel(1));
        assertEquals(1, curve.levelForTotalXp(0));
        assertEquals(1, curve.levelForTotalXp(-5)); // never below 1
    }

    @Test
    void cumulativeXpStrictlyIncreasesWithLevel() {
        long prev = -1;
        for (int l = 1; l <= curve.maxLevel(); l++) {
            long x = curve.totalXpForLevel(l);
            assertTrue(x > prev, "level " + l + " cumulative xp should exceed level " + (l - 1));
            prev = x;
        }
    }

    @Test
    void earlyLevelsAreBeginnerFriendly() {
        // Reaching level 2 should be quick — a handful of actions, not a grind.
        assertTrue(curve.totalXpForLevel(2) <= 100,
                "level 2 should cost <= 100 xp, was " + curve.totalXpForLevel(2));
    }

    @Test
    void levelForTotalXpSitsOnTheRightBoundary() {
        long atFive = curve.totalXpForLevel(5);
        assertEquals(5, curve.levelForTotalXp(atFive));
        assertEquals(4, curve.levelForTotalXp(atFive - 1));
        assertEquals(5, curve.levelForTotalXp(atFive + 1));
    }

    @Test
    void levelIsCappedAtMax() {
        long huge = Long.MAX_VALUE / 2;
        assertEquals(curve.maxLevel(), curve.levelForTotalXp(huge));
    }

    @Test
    void outOfRangeLevelsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> curve.totalXpForLevel(0));
        assertThrows(IllegalArgumentException.class, () -> curve.totalXpForLevel(curve.maxLevel() + 1));
    }
}
