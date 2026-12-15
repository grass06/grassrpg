package dev.minigame.rpg.worldgen;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The exact blocks of a {@link Blueprint}'s castle, relative to its centre at floor level: a paved
 * courtyard inside walls with corner towers and a gate, around a central keep. Pure, so growing a
 * castle from one size to the next can be worked out (and tested) as a difference between two plans.
 */
public final class CastlePlan {

    public enum Part { WALL, FLOOR, ROOF, ACCENT }

    /** A block relative to the castle's centre; y 0 is the first block above the floor. */
    public record Pos(int x, int y, int z) {
    }

    /** The blocks to take down and to put up to turn one castle into a bigger one. */
    public record Expansion(Map<Pos, Part> remove, Map<Pos, Part> place) {
    }

    private CastlePlan() {
    }

    public static Map<Pos, Part> of(Blueprint bp) {
        Map<Pos, Part> plan = new LinkedHashMap<>();
        int hw = bp.halfWidth();
        int hl = bp.halfLength();

        for (int x = -hw; x <= hw; x++) {
            for (int z = -hl; z <= hl; z++) {
                plan.put(new Pos(x, -1, z), Part.FLOOR);
            }
        }

        // perimeter wall with a gate gap
        for (int x = -hw; x <= hw; x++) {
            wallColumn(plan, x, -hl, bp.wallHeight(), bp.gate() == GateSide.NORTH && Math.abs(x) <= 1);
            wallColumn(plan, x, hl, bp.wallHeight(), bp.gate() == GateSide.SOUTH && Math.abs(x) <= 1);
        }
        for (int z = -hl; z <= hl; z++) {
            wallColumn(plan, -hw, z, bp.wallHeight(), bp.gate() == GateSide.WEST && Math.abs(z) <= 1);
            wallColumn(plan, hw, z, bp.wallHeight(), bp.gate() == GateSide.EAST && Math.abs(z) <= 1);
        }

        // corner towers with a beacon-like cap
        int towerHeight = bp.wallHeight() + 3;
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        wallColumn(plan, sx * hw + dx, sz * hl + dz, towerHeight, false);
                    }
                }
                plan.put(new Pos(sx * hw, towerHeight, sz * hl), Part.ACCENT);
            }
        }

        // central keep: hollow box with a doorway, a roof and a crown
        Blueprint.Keep k = bp.keep();
        for (int x = -k.halfWidth(); x <= k.halfWidth(); x++) {
            for (int z = -k.halfLength(); z <= k.halfLength(); z++) {
                if (Math.abs(x) == k.halfWidth() || Math.abs(z) == k.halfLength()) {
                    for (int y = 0; y < k.height(); y++) {
                        boolean doorway = z == -k.halfLength() && x == 0 && y <= 1;
                        if (!doorway) {
                            plan.put(new Pos(x, y, z), Part.WALL);
                        }
                    }
                }
                plan.put(new Pos(x, k.height(), z), Part.ROOF);
            }
        }
        plan.put(new Pos(0, k.height() + 1, 0), Part.ACCENT);
        return plan;
    }

    /** A column of wall; a gate column starts three blocks up, leaving the way through open. */
    private static void wallColumn(Map<Pos, Part> plan, int x, int z, int height, boolean gate) {
        for (int y = gate ? 3 : 0; y < height; y++) {
            plan.put(new Pos(x, y, z), Part.WALL);
        }
    }

    /**
     * How to grow {@code from} into {@code to}: the old outer walls come down and new ones go up
     * further out, and the keep rises over its old roof, which stays as an upper floor. Floors and
     * roofs are never removed, and nothing the old castle still has is placed again.
     */
    public static Expansion expansion(Blueprint from, Blueprint to) {
        Map<Pos, Part> before = of(from);
        Map<Pos, Part> after = of(to);
        Map<Pos, Part> remove = new LinkedHashMap<>();
        before.forEach((pos, part) -> {
            if ((part == Part.WALL || part == Part.ACCENT) && !after.containsKey(pos)) {
                remove.put(pos, part);
            }
        });
        Map<Pos, Part> place = new LinkedHashMap<>();
        after.forEach((pos, part) -> {
            if (!before.containsKey(pos)) {
                place.put(pos, part);
            }
        });
        return new Expansion(remove, place);
    }
}
