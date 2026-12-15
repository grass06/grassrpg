package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CityLayout.Cell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Finds the way through a city along its streets. */
public final class CityPaths {

    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private CityPaths() {
    }

    /**
     * The corners of the shortest walk from one cell to another over {@code walkable} ground, ending
     * with the destination. Empty if there is no way.
     */
    public static List<Cell> route(Set<Cell> walkable, Cell from, Cell to) {
        if (from.equals(to) || !walkable.contains(from) || !walkable.contains(to)) {
            return List.of();
        }
        Map<Cell, Cell> cameFrom = new HashMap<>();
        ArrayDeque<Cell> open = new ArrayDeque<>();
        cameFrom.put(from, from);
        open.add(from);
        while (!open.isEmpty() && !cameFrom.containsKey(to)) {
            Cell at = open.poll();
            for (int[] d : STEPS) {
                Cell next = new Cell(at.x() + d[0], at.z() + d[1]);
                boolean cutsCorner = d[0] != 0 && d[1] != 0
                        && !(walkable.contains(new Cell(next.x(), at.z())) && walkable.contains(new Cell(at.x(), next.z())));
                if (walkable.contains(next) && !cutsCorner && cameFrom.putIfAbsent(next, at) == null) {
                    open.add(next);
                }
            }
        }
        if (!cameFrom.containsKey(to)) {
            return List.of();
        }
        List<Cell> back = new ArrayList<>();
        for (Cell c = to; !c.equals(from); c = cameFrom.get(c)) {
            back.add(c);
        }
        Collections.reverse(back);
        List<Cell> corners = new ArrayList<>();
        Cell previous = from;
        for (int i = 0; i < back.size(); i++) {
            Cell c = back.get(i);
            boolean last = i == back.size() - 1;
            if (last || back.get(i + 1).x() - c.x() != c.x() - previous.x()
                    || back.get(i + 1).z() - c.z() != c.z() - previous.z()) {
                corners.add(c);
            }
            previous = c;
        }
        return corners;
    }
}
