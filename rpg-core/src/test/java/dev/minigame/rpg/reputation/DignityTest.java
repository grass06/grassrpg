package dev.minigame.rpg.reputation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DignityTest {

    @Test
    void newPlayersStartCommon() {
        assertEquals(DignityTier.COMMON, Dignity.START.tier());
        assertEquals(0, Dignity.START.score());
    }

    @Test
    void adjustingChangesTheTier() {
        Dignity d = Dignity.START.adjust(350);
        assertEquals(DignityTier.HONORED, d.tier());
        assertEquals(DignityTier.NOBLE, d.adjust(400).tier());
    }

    @Test
    void negativeDignityIsDisgraced() {
        assertEquals(DignityTier.DISGRACED, Dignity.START.adjust(-50).tier());
    }

    @Test
    void tierBoundariesAreInclusiveOnTheLowerEnd() {
        assertEquals(DignityTier.RESPECTED, new Dignity(100).tier());
        assertEquals(DignityTier.COMMON, new Dignity(99).tier());
    }
}
