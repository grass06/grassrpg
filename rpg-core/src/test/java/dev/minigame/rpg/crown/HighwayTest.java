package dev.minigame.rpg.crown;

import dev.minigame.rpg.crown.Highway.Cell;
import dev.minigame.rpg.crown.Highway.Stone;
import dev.minigame.rpg.crown.Highway.Town;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HighwayTest {

    /** Hills, a river along x = 300, and a steep mountain in between. */
    private static final Lay LAND = new Lay() {
        @Override
        public int height(int x, int z) {
            if (Math.abs(x - 300) < 8) {
                return 55;
            }
            double mountain = Math.max(0, 90 - Math.hypot(x - 150, z) * 1.2);
            return (int) (72 + 5 * Math.sin(x / 40.0) + 4 * Math.cos(z / 35.0) + mountain);
        }

        @Override
        public boolean built(int x, int z, int range) {
            return false;
        }
    };

    private static final List<Town> TOWNS = List.of(new Town(0, 0, 40, 40), new Town(500, 30, 30, 30), new Town(0, 400, 20, 20));

    @Test
    void everyTownIsOnTheNetworkOnce() {
        List<int[]> pairs = Highway.network(TOWNS);
        assertEquals(2, pairs.size());
        assertEquals(Set.of(1, 2), new HashSet<>(List.of(pairs.get(0)[1], pairs.get(1)[1])));
        assertTrue(Highway.network(TOWNS.subList(0, 1)).isEmpty());
    }

    @Test
    void aRoadCanBeWalkedAndDrivenFromGateToGate() {
        Map<Cell, Stone> road = Highway.build(TOWNS, LAND);
        road.values().removeIf(Stone::lamp);
        for (Cell c : road.keySet()) {
            assertTrue(TOWNS.stream().noneMatch(t -> t.contains(c.x(), c.z(), 0)), "in town at " + c);
        }
        Cell start = new Cell(41, 0);
        assertTrue(road.containsKey(start));
        Set<Cell> seen = new HashSet<>(Set.of(start));
        ArrayDeque<Cell> open = new ArrayDeque<>(seen);
        while (!open.isEmpty()) {
            Cell c = open.poll();
            for (Cell n : List.of(new Cell(c.x() + 1, c.z()), new Cell(c.x() - 1, c.z()), new Cell(c.x(), c.z() + 1), new Cell(c.x(), c.z() - 1))) {
                if (road.containsKey(n) && Math.abs(road.get(n).y() - road.get(c).y()) <= 1 && seen.add(n)) {
                    open.add(n);
                }
            }
        }
        assertTrue(seen.contains(new Cell(500 - 31, 30)) || seen.contains(new Cell(500, 30 - 31)) || seen.contains(new Cell(500, 61)), "never gets there");
    }

    @Test
    void itGoesOverTheRiverAndAroundTheMountain() {
        Map<Cell, Stone> road = Highway.build(TOWNS.subList(0, 2), LAND);
        assertTrue(road.entrySet().stream().anyMatch(e -> e.getKey().x() == 300 && e.getValue().bridge() && e.getValue().y() > Lay.WATER));
        assertTrue(road.values().stream().allMatch(s -> s.y() < 115), "over the top");
        assertTrue(road.values().stream().anyMatch(Stone::lamp));
        assertEquals(road, Highway.build(TOWNS.subList(0, 2), LAND));
    }
}
