package dev.minigame.rpg.worldgen;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SiteSurveyTest {

    private static final int FEET = 64;

    /** Level ground with its surface just below y=64, plus a set of edits. */
    private static final class Land implements SiteSurvey.Ground {
        final Set<String> added = new HashSet<>();
        final Set<String> dug = new HashSet<>();

        @Override public boolean solid(int x, int y, int z) {
            String at = x + "," + y + "," + z;
            return added.contains(at) || y < FEET && !dug.contains(at);
        }

        @Override public boolean clear(int x, int y, int z) {
            return !solid(x, y, z);
        }
    }

    private final Land land = new Land();

    private SiteSurvey.Result survey() {
        return SiteSurvey.survey(land, 100, FEET, 200, 5, 6, 10);
    }

    @Test
    void levelGroundPasses() {
        SiteSurvey.Result r = survey();
        assertTrue(r.flat());
        assertEquals(11 * 13, r.columns());
    }

    @Test
    void aSingleBumpOrHoleFails() {
        land.added.add("103,64,200");
        assertFalse(survey().flat());
        land.added.clear();
        land.dug.add("100,63,194");
        SiteSurvey.Result r = survey();
        assertEquals(1, r.uneven());
        assertEquals(SiteSurvey.Problem.HOLE, r.nearest().problem());
        assertEquals(194, r.nearest().z());
    }

    @Test
    void somethingOverheadBlocksTheSiteOnlyWithinBuildingHeight() {
        land.added.add("100,73,200");
        assertEquals(SiteSurvey.Problem.BLOCKED, survey().nearest().problem());
        land.added.clear();
        land.added.add("100,74,200");
        assertTrue(survey().flat(), "ten blocks up is out of the way");
    }

    @Test
    void groundOutsideTheFootprintDoesNotMatter() {
        land.added.add("106,64,200");
        land.dug.add("100,63,207");
        assertTrue(survey().flat());
    }

    @Test
    void reportsHowManySpotsAreOffAndTheNearestOne() {
        land.added.add("105,64,206");
        land.added.add("101,64,200");
        land.dug.add("96,63,200");
        SiteSurvey.Result r = survey();
        assertEquals(3, r.uneven());
        assertEquals(101, r.nearest().x());
        assertEquals(200, r.nearest().z());
    }

    @Test
    void aRingSurveyIgnoresWhatIsAlreadyBuiltInside() {
        land.added.add("102,64,202"); // inside the old castle
        assertTrue(SiteSurvey.surveyRing(land, 100, FEET, 200, 3, 3, 5, 6, 10).flat());
        land.added.add("104,64,200"); // just outside it
        SiteSurvey.Result r = SiteSurvey.surveyRing(land, 100, FEET, 200, 3, 3, 5, 6, 10);
        assertEquals(1, r.uneven());
        assertEquals(11 * 13 - 7 * 7, r.columns());
    }
}
