package dev.minigame.rpg.worldgen;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class KingdomGeneratorTest {

    @Test
    void sameSeedAlwaysProducesTheSameKingdom() {
        Blueprint a = KingdomGenerator.generate(12345L, 4);
        Blueprint b = KingdomGenerator.generate(12345L, 4);
        assertEquals(a, b);
    }

    @Test
    void theKeepFitsInsideTheWalls() {
        for (long seed = 0; seed < 200; seed++) {
            Blueprint bp = KingdomGenerator.generate(seed, 8);
            assertTrue(bp.keep().halfWidth() < bp.halfWidth(), "keep narrower than courtyard, seed " + seed);
            assertTrue(bp.keep().halfLength() < bp.halfLength(), "keep shorter than courtyard, seed " + seed);
            assertTrue(bp.keep().height() > bp.wallHeight(), "keep taller than walls, seed " + seed);
        }
    }

    @Test
    void biggerTerritoryGivesABiggerCourtyard() {
        Blueprint small = KingdomGenerator.generate(777L, 1);
        Blueprint large = KingdomGenerator.generate(777L, 16);
        assertTrue(large.halfWidth() > small.halfWidth());
    }

    @Test
    void differentSeedsProduceVariety() {
        Set<String> shapes = new HashSet<>();
        for (long seed = 0; seed < 40; seed++) {
            Blueprint bp = KingdomGenerator.generate(seed, 6);
            shapes.add(bp.palette().wall() + bp.halfWidth() + "x" + bp.halfLength() + bp.gate());
        }
        assertTrue(shapes.size() > 20, "expected plenty of distinct kingdoms, got " + shapes.size());
    }

    @Test
    void paletteIsStableForASeed() {
        assertEquals(Palettes.forSeed(42L), KingdomGenerator.generate(42L, 3).palette());
    }
}
