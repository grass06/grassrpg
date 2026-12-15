package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CityLayout.Cell;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class GradeTest {

    private static final int REACH = 45;
    /** A castle in the middle whose ground lies at 89. */
    private static final Function<Cell, Integer> CASTLE =
            c -> Math.max(Math.abs(c.x()), Math.abs(c.z())) <= 12 ? 89 : null;

    private static Grade grade(Function<Cell, Integer> natural) {
        return new Grade(REACH, REACH, CASTLE, natural);
    }

    private static void assertNoLedges(Grade g) {
        for (int x = -REACH; x < REACH; x++) {
            for (int z = -REACH; z < REACH; z++) {
                int here = g.at(new Cell(x, z));
                assertTrue(Math.abs(here - g.at(new Cell(x + 1, z))) <= 1, "ledge at " + x + "," + z);
                assertTrue(Math.abs(here - g.at(new Cell(x, z + 1))) <= 1, "ledge at " + x + "," + z);
            }
        }
    }

    @Test
    void levelLandStaysAsItIs() {
        Grade g = grade(c -> 89);
        assertEquals(89, g.at(new Cell(45, -45)));
        assertNoLedges(g);
    }

    /** What went wrong once: the castle on a plateau whose edge ran through the city. */
    @Test
    void aCliffThroughTheCityIsBuiltUp() {
        Grade g = grade(c -> c.x() < -28 ? 70 : 89);
        assertNoLedges(g);
        assertEquals(89, g.at(new Cell(-28, 0)));
        assertTrue(g.at(new Cell(-38, 0)) >= 84);
    }

    @Test
    void aHillInTheCityIsDugAwayToAGentleClimb() {
        Grade g = grade(c -> c.x() > 20 ? 120 : 89);
        assertNoLedges(g);
        assertEquals(89, g.at(new Cell(12, 0)));
        assertTrue(g.at(new Cell(24, 0)) <= 95);
    }

    @Test
    void gentleSlopesAreFollowed() {
        Grade g = grade(c -> 89 + Math.max(0, c.x() - 12) / 4);
        assertNoLedges(g);
        for (int x = -45; x <= 45; x++) {
            assertEquals(89 + Math.max(0, x - 12) / 4.0, g.at(new Cell(x, 3)), 1.0);
        }
    }

    @Test
    void unknownLandIsFilledInFromAround() {
        Grade g = grade(c -> c.x() == 30 ? null : 89);
        assertNoLedges(g);
        assertEquals(89, g.at(new Cell(30, 0)), 1);
    }
}
