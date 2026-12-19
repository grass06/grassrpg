package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.worldgen.Buildings.Kind;
import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.CityLayout.Plot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CityLayoutTest {

    /** New cities of many seeds, and ones around every size of old castle. */
    private static List<CityLayout> layouts() {
        List<CityLayout> all = new ArrayList<>();
        for (long seed = 0; seed < 60; seed++) {
            all.add(KingdomGenerator.layout(seed, seed % 2 == 0, (int) seed * 100, 7, 0));
            all.add(KingdomGenerator.layout(seed, seed % 2 == 0, (int) seed * 100, 7, 1 + (int) seed % 5));
            if (seed % 10 < 4) {
                all.add(KingdomGenerator.layout(seed, seed % 2 == 0, (int) seed * 100, 7, 0, 2 + (int) seed % 3));
            }
        }
        return all;
    }

    private static List<Cell> cells(Plot p) {
        List<Cell> cells = new ArrayList<>();
        for (int x = p.x1(); x <= p.x2(); x++) {
            for (int z = p.z1(); z <= p.z2(); z++) {
                cells.add(new Cell(x, z));
            }
        }
        return cells;
    }

    @Test
    void castleBuildingsStreetsAndWallNeverOverlap() {
        for (CityLayout city : layouts()) {
            Map<Cell, String> used = new HashMap<>();
            cells(city.castle()).forEach(c -> used.put(c, "castle"));
            for (Plot p : city.plots()) {
                cells(p).forEach(c -> assertNull(used.put(c, "plot " + p.id()), "overlap at " + c));
            }
            city.streets().keySet().forEach(c -> assertNull(used.put(c, "street"), "street over something at " + c));
            city.wall().forEach((c, spot) -> {
                if (spot.part() != CityLayout.WallPart.GATE) {
                    assertNull(used.get(c), "wall over " + used.get(c) + " at " + c);
                }
            });
        }
    }

    @Test
    void everyPlotFitsItsBuildingAndHasAStreetInFront() {
        for (CityLayout city : layouts()) {
            for (Plot p : city.plots()) {
                assertTrue(p.width() >= Buildings.MIN_WIDTH, "width " + p.width());
                assertEquals(Buildings.DEPTH * p.width(), cells(p).size());
                Integer streetLevel = city.streets().get(p.place(p.width() / 2, -1));
                assertNotNull(streetLevel, "no street before " + p);
                assertTrue(streetLevel <= p.level(), "the street must be there first");
            }
        }
    }

    @Test
    void everyLevelAddsToTheCityAndItHasEverythingACityNeeds() {
        for (CityLayout city : layouts()) {
            for (int level = 1; level < CityLayout.WALL_LEVEL; level++) {
                int at = level;
                assertTrue(city.plots().stream().filter(p -> p.level() == at).count() >= 4, "level " + level);
            }
            Set<Kind> start = city.plots().stream().filter(p -> p.level() == 1).map(Plot::kind).collect(Collectors.toSet());
            assertTrue(start.containsAll(EnumSet.of(Kind.MARKET, Kind.TAVERN, Kind.HOUSE)), start.toString());
            Set<Kind> all = city.plots().stream().map(Plot::kind).collect(Collectors.toSet());
            assertEquals(EnumSet.allOf(Kind.class), all);
            assertTrue(city.plots().stream().filter(p -> p.kind() == Kind.HOUSE).count() >= 10);
        }
    }

    @Test
    void fullyGrownCitiesAtTheMinimumDistanceNeverTouch() {
        for (long seed = 0; seed < 200; seed++) {
            CityLayout city = KingdomGenerator.layout(seed, true, 0, 0, 0);
            int max = City.MAX_LEVEL;
            assertTrue(2 * Math.max(city.reachX(max), city.reachZ(max)) < City.MIN_DISTANCE);
            for (Cell c : city.streets().keySet()) {
                assertTrue(Math.abs(c.x()) <= city.reachX(max) && Math.abs(c.z()) <= city.reachZ(max));
            }
            for (Cell c : city.wall().keySet()) {
                assertTrue(Math.abs(c.x()) < city.reachX(max) && Math.abs(c.z()) < city.reachZ(max));
            }
        }
    }

    @Test
    void everyDistrictMakesTheCityBigger() {
        CityLayout small = KingdomGenerator.layout(4, true, 0, 0, 0);
        CityLayout great = KingdomGenerator.layout(4, true, 0, 0, 0, 4);
        assertEquals(small.reachX(5) + 3 * 13, great.reachX(5));
        assertEquals(small.reachX(2), great.reachX(2));
        assertTrue(great.plots().size() > 3 * small.plots().size(), great.plots().size() + " plots");
        assertEquals(small.plots(), KingdomGenerator.layout(4, true, 0, 0, 0, 1).plots());
    }

    @Test
    void theFirstTwoLevelsFitOnOneClaimWhereverInAChunkTheFounderStands() {
        for (long seed = 0; seed < 200; seed++) {
            CityLayout city = KingdomGenerator.layout(seed, true, 0, 0, 0);
            assertTrue(city.reachX(2) <= 32 && city.reachZ(2) <= 32);
        }
    }

    @Test
    void theWallIsClosedExceptAtItsGates() {
        CityLayout city = KingdomGenerator.layout(3, true, 0, 0, 0);
        Set<Cell> wall = city.wall().keySet();
        Set<Cell> reached = new HashSet<>(Set.of(new Cell(0, 0)));
        java.util.ArrayDeque<Cell> open = new java.util.ArrayDeque<>(reached);
        while (!open.isEmpty()) {
            Cell c = open.poll();
            assertTrue(Math.abs(c.x()) < 60 && Math.abs(c.z()) < 60, "got out");
            for (Cell n : List.of(new Cell(c.x() + 1, c.z()), new Cell(c.x() - 1, c.z()), new Cell(c.x(), c.z() + 1), new Cell(c.x(), c.z() - 1))) {
                if (!wall.contains(n) && reached.add(n)) {
                    open.add(n);
                }
            }
        }
        assertEquals(4, city.wallSections().stream().filter(s -> s.values().stream()
                .anyMatch(w -> w.part() == CityLayout.WallPart.GATE)).count());
        assertEquals(wall.size(), city.wallSections().stream().mapToInt(Map::size).sum());
    }

    @Test
    void peopleCanWalkFromEveryBuildingToEveryOther() {
        Style style = Style.of(Palettes.forSeed(0));
        for (CityLayout city : layouts()) {
            for (int level : new int[] {1, 2, 4}) {
                List<Plot> built = city.plots().stream().filter(p -> p.level() <= level).toList();
                Set<Cell> ground = city.walkable(level, built.stream().map(Plot::id).toList(), style);
                Cell start = new Cell(city.castle().x2() + 3, 0);
                for (Plot p : built) {
                    for (Pos spot : city.design(p, style).spots()) {
                        Cell to = p.place(spot.x(), spot.z());
                        List<Cell> way = CityPaths.route(ground, start, to);
                        assertFalse(way.isEmpty(), "no way to " + p + " at level " + level);
                        assertEquals(to, way.getLast());
                    }
                }
            }
        }
    }

    @Test
    void guardhousesInABigCityDoNotStandInARow() {
        for (GateSide gate : GateSide.values()) {
            CityLayout staggered = new CityLayout(11, 11, gate, 7L, 5, City.PLAN);
            CityLayout old = new CityLayout(11, 11, gate, 7L, 5, 0);
            assertTrue(neighbours(old) >= 3, "the old way lined them up from the gate: " + neighbours(old));
            assertEquals(0, neighbours(staggered), gate.toString());
            assertEquals(old.plots().size(), staggered.plots().size(), "only what is built where changes");
        }
        CityLayout old = new CityLayout(13, 10, GateSide.EAST, 3L, 4, 0);
        CityLayout now = new CityLayout(13, 10, GateSide.EAST, 3L, 4, City.PLAN);
        assertEquals(kinds(old), kinds(now), "the same buildings, only moved about");
    }

    private static Map<Kind, Long> kinds(CityLayout layout) {
        return layout.plots().stream().collect(Collectors.groupingBy(Plot::kind, Collectors.counting()));
    }

    /** Guardhouses next to another one, a street apart at most. */
    private static long neighbours(CityLayout layout) {
        List<Plot> guards = layout.plots().stream().filter(p -> p.kind() == Kind.GUARDHOUSE && p.id() >= 0).toList();
        return guards.stream().filter(a -> guards.stream().anyMatch(b -> b != a
                && Math.abs((a.x1() + a.x2()) - (b.x1() + b.x2())) / 2 <= 14
                && Math.abs((a.z1() + a.z2()) - (b.z1() + b.z2())) / 2 <= 14)).count();
    }

    @Test
    void aCityKeepsHowItsPlotsWereDealt() {
        City now = new City("Avalon", "world", 10, 64, -20, 5, 0, 4, Map.of(3, 70));
        assertEquals(City.PLAN, now.plan());
        assertEquals(now, City.stored("Avalon", "world", 10, 64, -20, 5, now.layoutText()));
        City before = City.stored("Avalon", "world", 10, 64, -20, 4, "0;3:70;4");
        assertEquals(0, before.plan(), "cities saved before keep the old dealing");
        assertEquals("0;3:70;4", before.layoutText());
        assertEquals(0, before.expanded().with(5, 71).plan());
    }
}
