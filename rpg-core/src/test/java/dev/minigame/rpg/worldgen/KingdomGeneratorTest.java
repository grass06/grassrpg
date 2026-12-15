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

    @Test
    void oneClaimsWorthOfLandGivesAModestCastleThatFitsOnIt() {
        for (long seed = 0; seed < 200; seed++) {
            Blueprint first = KingdomGenerator.forTerritory(seed, 25);
            assertTrue(first.footprintHalfWidth() <= 17 && first.footprintHalfLength() <= 17, "seed " + seed);
            Blueprint largest = KingdomGenerator.forTerritory(seed, 10_000);
            assertTrue(largest.footprintHalfWidth() <= 32, "a 5x5 claim reaches at least 32 blocks each way");
        }
        assertTrue(KingdomGenerator.forTerritory(7, 75).halfWidth() > KingdomGenerator.forTerritory(7, 25).halfWidth());
    }
}
