package dev.minigame.rpg.worldgen;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks whether a building site is level enough to build on, and works out the digging and filling
 * that will finish the job. Small rises and dips, shallow water, trees and plants are dealt with;
 * real hills, cliffs, deep water and anything people have made are not. When a site is refused, the
 * result says how many spots are wrong and where the nearest one is.
 */
public final class SiteSurvey {

    /** Natural ground may stand this many blocks above the floor and still be dug away. */
    public static final int MAX_RISE = 3;
    /** Holes and water up to this many blocks deep are filled in. */
    public static final int MAX_DIP = 3;
    /** Trees are cleared to this height, so no crowns are left hanging over the castle. */
    static final int TREE_HEIGHT = 32;

    /** What a block means to a builder. */
    public enum Kind {
        AIR,
        /** Grass, flowers, snow: cleared without a thought. */
        PLANT,
        /** Trunks, leaves, cactus and the like: cleared, however tall. */
        TREE,
        /** Water or lava. */
        LIQUID,
        /** Natural ground: dug away if it isn't too high. */
        GROUND,
        /** Other solid blocks, probably placed by someone. Fine to pave over, never removed. */
        BUILT,
        /** Chests, signs, crops: never touched at all. */
        PROTECTED
    }

    /** The blocks of the site. */
    public interface Ground {
        Kind kind(int x, int y, int z);
    }

    public enum Problem {
        /** Too high to dig away. */
        HILL,
        /** Too deep to fill. */
        DROP,
        /** Water or lava standing above the floor. */
        FLOODED,
        /** Something people made. */
        BUILT_ON
    }

    /** A column that rules the site out. */
    public record Spot(int x, int z, Problem problem) {
    }

    /** A block position in the world. */
    public record Cell(int x, int y, int z) {
    }

    /**
     * @param problems how many columns can't be levelled
     * @param nearest  the one closest to the middle of the site, or null if there are none
     * @param cut      blocks to clear
     * @param fill     blocks to fill with earth
     */
    public record Result(int columns, int problems, Spot nearest, List<Cell> cut, List<Cell> fill) {
        public boolean buildable() {
            return problems == 0;
        }
    }

    private SiteSurvey() {
    }

    /** Surveys the columns x1..x2, z1..z2, {@code height} blocks up from {@code floorY}. */
    public static Result survey(Ground ground, int x1, int z1, int x2, int z2, int floorY, int height) {
        return survey(ground, x1, z1, x2, z2, floorY, height, MAX_RISE, MAX_DIP);
    }

    /** The same, but digging away up to {@code maxRise} blocks and filling holes up to {@code maxDip} deep. */
    public static Result survey(Ground ground, int x1, int z1, int x2, int z2, int floorY, int height, int maxRise, int maxDip) {
        int problems = 0;
        Spot nearest = null;
        long nearestD = Long.MAX_VALUE;
        List<Cell> cut = new ArrayList<>();
        List<Cell> fill = new ArrayList<>();
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                Problem p = above(ground, x, floorY, z, height, maxRise, cut);
                if (p == null) {
                    p = below(ground, x, floorY, z, maxDip, fill);
                }
                if (p == null) {
                    continue;
                }
                problems++;
                long dx = 2L * x - x1 - x2;
                long dz = 2L * z - z1 - z2;
                if (dx * dx + dz * dz < nearestD) {
                    nearestD = dx * dx + dz * dz;
                    nearest = new Spot(x, z, p);
                }
            }
        }
        return new Result((x2 - x1 + 1) * (z2 - z1 + 1), problems, nearest, List.copyOf(cut), List.copyOf(fill));
    }

    /** Collects what has to be cleared above the floor, or says why it can't be. */
    private static Problem above(Ground ground, int x, int floorY, int z, int height, int maxRise, List<Cell> cut) {
        for (int dy = 0; dy < Math.max(height, TREE_HEIGHT); dy++) {
            Kind kind = ground.kind(x, floorY + dy, z);
            if (dy >= height && kind != Kind.TREE && (kind != Kind.GROUND || dy > maxRise)) {
                continue; // above the building only leftover treetops and hilltops matter
            }
            switch (kind) {
                case AIR -> {
                    continue;
                }
                case LIQUID -> {
                    return Problem.FLOODED;
                }
                case BUILT, PROTECTED -> {
                    return Problem.BUILT_ON;
                }
                case GROUND -> {
                    if (dy >= maxRise) {
                        return Problem.HILL;
                    }
                }
                case PLANT, TREE -> {
                }
            }
            cut.add(new Cell(x, floorY + dy, z));
        }
        return null;
    }

    /** Collects what has to be filled up to floor level, or says why it can't be. */
    private static Problem below(Ground ground, int x, int floorY, int z, int maxDip, List<Cell> fill) {
        if (ground.kind(x, floorY - 1, z) == Kind.PROTECTED) {
            return Problem.BUILT_ON; // don't pave over a chest
        }
        List<Cell> gap = new ArrayList<>();
        for (int depth = 1; depth <= maxDip + 1; depth++) {
            Kind kind = ground.kind(x, floorY - depth, z);
            if (kind == Kind.GROUND || kind == Kind.BUILT || kind == Kind.PROTECTED) {
                fill.addAll(gap);
                return null;
            }
            gap.add(new Cell(x, floorY - depth, z));
        }
        return Problem.DROP;
    }
}
