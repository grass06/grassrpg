package dev.minigame.rpg.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DamageCalculatorTest {

    @Test
    void beginnerDealsMeaningfulDamage() {
        // Level 1 with a basic weapon (base 5) should do a useful chunk, not a pinprick.
        double dmg = DamageCalculator.baseDamage(1, 5.0);
        assertEquals(5.0, dmg, 1e-9, "level 1 should deal the weapon's base");
    }

    @Test
    void damageScalesWithLevelButNotExplosively() {
        double l1 = DamageCalculator.baseDamage(1, 5.0);
        double l50 = DamageCalculator.baseDamage(50, 5.0);
        double l100 = DamageCalculator.baseDamage(100, 5.0);
        assertTrue(l50 > l1 && l100 > l50, "higher level hits harder");
        // "somewhat skill-based, not too much": max level should be a few times a beginner, not 100x.
        assertTrue(l100 <= l1 * 6.0, "level 100 should be at most ~6x a beginner, was " + (l100 / l1));
        assertTrue(l100 >= l1 * 2.0, "level 100 should be at least ~2x a beginner");
    }

    @Test
    void defenseGivesDiminishingReturnsAndNeverGoesNegative() {
        double raw = 100.0;
        assertEquals(100.0, DamageCalculator.mitigate(raw, 0), 1e-9);
        assertEquals(50.0, DamageCalculator.mitigate(raw, 100), 1e-9);  // 100 def halves
        assertEquals(25.0, DamageCalculator.mitigate(raw, 300), 1e-9);  // 300 def quarters
        assertTrue(DamageCalculator.mitigate(raw, 10_000) > 0, "mitigation never reaches zero");
    }

    @Test
    void negativeDefenseIsTreatedAsZero() {
        assertEquals(100.0, DamageCalculator.mitigate(100.0, -50), 1e-9);
    }

    @Test
    void levelMustBeValid() {
        assertThrows(IllegalArgumentException.class, () -> DamageCalculator.baseDamage(0, 5.0));
        assertThrows(IllegalArgumentException.class, () -> DamageCalculator.baseDamage(1, -1.0));
    }

    @Test
    void fullHitCombinesScalingAndMitigation() {
        double expectedBase = DamageCalculator.baseDamage(10, 8.0);
        double expected = DamageCalculator.mitigate(expectedBase, 50);
        assertEquals(expected, DamageCalculator.damage(10, 8.0, 50), 1e-9);
    }
}
