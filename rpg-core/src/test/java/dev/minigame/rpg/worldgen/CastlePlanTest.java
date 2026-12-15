package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.kingdom.Capital;
import dev.minigame.rpg.worldgen.CastlePlan.Part;
import dev.minigame.rpg.worldgen.CastlePlan.Pos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CastlePlanTest {

    @Test
    void everyLevelIsBiggerInEveryDirectionAndKeepsItsCharacter() {
        for (long seed = 0; seed < 100; seed++) {
            for (int level = 2; level <= Capital.MAX_LEVEL; level++) {
                Blueprint small = KingdomGenerator.forLevel(seed, level - 1);
                Blueprint big = KingdomGenerator.forLevel(seed, level);
                assertTrue(big.halfWidth() >= small.halfWidth() + 3, "new towers must clear the old ones");
                assertTrue(big.halfLength() >= small.halfLength() + 3);
                assertTrue(big.keep().height() > small.keep().height());
                assertEquals(small.keep().halfWidth(), big.keep().halfWidth());
                assertEquals(small.gate(), big.gate());
                assertEquals(small.palette(), big.palette());
            }
        }
    }

    @Test
    void theLargestCapitalFitsOnOneClaim() {
        for (long seed = 0; seed < 500; seed++) {
            Blueprint bp = KingdomGenerator.forLevel(seed, Capital.MAX_LEVEL);
            assertTrue(bp.footprintHalfWidth() <= 32 && bp.footprintHalfLength() <= 32, "seed " + seed);
        }
    }

    @Test
    void thePlanStaysWithinTheBlueprintsFootprintAndHeight() {
        for (long seed = 0; seed < 50; seed++) {
            Blueprint bp = KingdomGenerator.forLevel(seed, 3);
            for (Pos p : CastlePlan.of(bp).keySet()) {
                assertTrue(Math.abs(p.x()) <= bp.footprintHalfWidth() && Math.abs(p.z()) <= bp.footprintHalfLength());
                assertTrue(p.y() >= -1 && p.y() < bp.totalHeight());
            }
        }
    }

    @Test
    void expandingTurnsTheOldCastleIntoTheNewOnePlusTheOldRoofAsAFloor() {
        for (long seed = 0; seed < 50; seed++) {
            Blueprint from = KingdomGenerator.forLevel(seed, 2);
            Blueprint to = KingdomGenerator.forLevel(seed, 3);
            CastlePlan.Expansion e = CastlePlan.expansion(from, to);

            Map<Pos, Part> world = new HashMap<>(CastlePlan.of(from));
            e.remove().keySet().forEach(world::remove);
            e.place().forEach((pos, part) -> assertNull(world.put(pos, part), "never overwrites standing parts"));

            Map<Pos, Part> wanted = CastlePlan.of(to);
            for (Pos pos : wanted.keySet()) {
                assertTrue(world.containsKey(pos), pos + " missing, seed " + seed);
            }
            world.keySet().removeAll(wanted.keySet());
            for (Map.Entry<Pos, Part> left : world.entrySet()) {
                assertEquals(Part.ROOF, left.getValue(), "seed " + seed);
                assertEquals(from.keep().height(), left.getKey().y());
            }
        }
    }

    @Test
    void expandingNeverRemovesFloorsOrRoofs() {
        CastlePlan.Expansion e = CastlePlan.expansion(KingdomGenerator.forLevel(9, 1), KingdomGenerator.forLevel(9, 2));
        assertFalse(e.remove().isEmpty());
        assertTrue(e.remove().values().stream().allMatch(p -> p == Part.WALL || p == Part.ACCENT));
    }
}
