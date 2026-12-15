package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.SiteSurvey.Cell;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import dev.minigame.rpg.worldgen.SiteSurvey.Problem;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SiteSurveyTest {

    private static final int FEET = 64;

    /** Level ground with its surface just below y=64, plus a set of edits. */
    private final Map<Cell, Kind> edits = new HashMap<>();

    private Kind kind(int x, int y, int z) {
        return edits.getOrDefault(new Cell(x, y, z), y < FEET ? Kind.GROUND : Kind.AIR);
    }

    private void column(int x, int z, int fromY, int toY, Kind kind) {
        for (int y = fromY; y <= toY; y++) {
            edits.put(new Cell(x, y, z), kind);
        }
    }

    private SiteSurvey.Result survey() {
        return SiteSurvey.survey(this::kind, 100, FEET, 200, 5, 6, 10);
    }

    private void assertRefused(Problem problem) {
        SiteSurvey.Result r = survey();
        assertFalse(r.buildable());
        assertEquals(problem, r.nearest().problem());
    }

    @Test
    void levelGroundNeedsNoWork() {
        SiteSurvey.Result r = survey();
        assertTrue(r.buildable());
        assertEquals(11 * 13, r.columns());
        assertTrue(r.cut().isEmpty() && r.fill().isEmpty());
    }

    @Test
    void smallRisesAreDugAwayWithTheGrassOnTop() {
        column(101, 200, 64, 66, Kind.GROUND);
        edits.put(new Cell(101, 67, 200), Kind.PLANT);
        SiteSurvey.Result r = survey();
        assertTrue(r.buildable());
        assertEquals(List.of(new Cell(101, 64, 200), new Cell(101, 65, 200), new Cell(101, 66, 200), new Cell(101, 67, 200)), r.cut());
    }

    @Test
    void hillsAreRefused() {
        column(101, 200, 64, 67, Kind.GROUND);
        assertRefused(Problem.HILL);
    }

    @Test
    void dipsAndShallowWaterAreFilled() {
        column(101, 200, 61, 63, Kind.LIQUID);
        edits.put(new Cell(102, 63, 200), Kind.AIR);
        SiteSurvey.Result r = survey();
        assertTrue(r.buildable());
        assertEquals(Set.of(new Cell(101, 63, 200), new Cell(101, 62, 200), new Cell(101, 61, 200), new Cell(102, 63, 200)),
                Set.copyOf(r.fill()));
    }

    @Test
    void cliffsAndDeepWaterAreRefused() {
        column(101, 200, 60, 63, Kind.LIQUID);
        assertRefused(Problem.DROP);
        edits.clear();
        column(101, 200, 60, 63, Kind.AIR);
        assertRefused(Problem.DROP);
    }

    @Test
    void waterAboveTheFloorIsRefused() {
        edits.put(new Cell(101, 64, 200), Kind.LIQUID);
        assertRefused(Problem.FLOODED);
    }

    @Test
    void treesAreClearedRightToTheTop() {
        column(101, 200, 64, 80, Kind.TREE);
        SiteSurvey.Result r = survey();
        assertTrue(r.buildable());
        assertEquals(17, r.cut().size());
    }

    @Test
    void thingsPeopleMadeAreNeverClearedOrBuried() {
        edits.put(new Cell(101, 65, 200), Kind.BUILT);
        assertRefused(Problem.BUILT_ON);
        edits.clear();
        edits.put(new Cell(101, 64, 200), Kind.PROTECTED);
        assertRefused(Problem.BUILT_ON);
        edits.clear();
        edits.put(new Cell(101, 63, 200), Kind.PROTECTED);
        assertRefused(Problem.BUILT_ON);
    }

    @Test
    void aBuiltFloorIsFineToPaveOver() {
        edits.put(new Cell(101, 63, 200), Kind.BUILT);
        assertTrue(survey().buildable());
    }

    @Test
    void whatIsHighAboveOrOutsideTheSiteDoesNotMatter() {
        edits.put(new Cell(100, 74, 200), Kind.BUILT);
        column(106, 200, 64, 80, Kind.GROUND);
        column(100, 207, 40, 63, Kind.AIR);
        SiteSurvey.Result r = survey();
        assertTrue(r.buildable());
        assertTrue(r.cut().isEmpty() && r.fill().isEmpty());
    }

    @Test
    void reportsHowManySpotsAreWrongAndTheNearestOne() {
        column(105, 206, 64, 70, Kind.GROUND);
        column(102, 200, 64, 70, Kind.GROUND);
        column(96, 200, 50, 63, Kind.AIR);
        SiteSurvey.Result r = survey();
        assertEquals(3, r.problems());
        assertEquals(102, r.nearest().x());
        assertEquals(200, r.nearest().z());
    }

    @Test
    void aRingSurveyLeavesWhatIsAlreadyBuiltInsideAlone() {
        edits.put(new Cell(102, 64, 202), Kind.BUILT); // inside the old castle
        edits.put(new Cell(101, 64, 200), Kind.PLANT);
        SiteSurvey.Result r = SiteSurvey.surveyRing(this::kind, 100, FEET, 200, 3, 3, 5, 6, 10);
        assertTrue(r.buildable());
        assertTrue(r.cut().isEmpty());
        assertEquals(11 * 13 - 7 * 7, r.columns());
        edits.put(new Cell(104, 64, 200), Kind.BUILT); // just outside it
        assertEquals(1, SiteSurvey.surveyRing(this::kind, 100, FEET, 200, 3, 3, 5, 6, 10).problems());
    }
}
