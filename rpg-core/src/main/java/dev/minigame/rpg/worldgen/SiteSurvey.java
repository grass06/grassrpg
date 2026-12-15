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
    private static final int TREE_HEIGHT = 32;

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
     * @param nearest  the one closest to the centre, or null if there are none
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

    /** Surveys the columns within {@code halfX}/{@code halfZ} of the centre, {@code height} blocks up from {@code floorY}. */
    public static Result survey(Ground ground, int centreX, int floorY, int centreZ, int halfX, int halfZ, int height) {
        return surveyRing(ground, centreX, floorY, centreZ, -1, -1, halfX, halfZ, height);
    }

    /**
     * Surveys only the ring an expansion will add: the columns within {@code halfX}/{@code halfZ} but
     * outside the {@code oldHalfX}/{@code oldHalfZ} already built on.
     */
    public static Result surveyRing(Ground ground, int centreX, int floorY, int centreZ, int oldHalfX, int oldHalfZ,
                                    int halfX, int halfZ, int height) {
        int columns = 0;
        int problems = 0;
        Spot nearest = null;
        long nearestD = Long.MAX_VALUE;
        List<Cell> cut = new ArrayList<>();
        List<Cell> fill = new ArrayList<>();
        for (int dx = -halfX; dx <= halfX; dx++) {
            for (int dz = -halfZ; dz <= halfZ; dz++) {
                if (Math.abs(dx) <= oldHalfX && Math.abs(dz) <= oldHalfZ) {
                    continue;
                }
                columns++;
                int x = centreX + dx;
                int z = centreZ + dz;
                Problem p = above(ground, x, floorY, z, height, cut);
                if (p == null) {
                    p = below(ground, x, floorY, z, fill);
                }
                if (p == null) {
                    continue;
                }
                problems++;
                long d = (long) dx * dx + (long) dz * dz;
                if (d < nearestD) {
                    nearestD = d;
                    nearest = new Spot(x, z, p);
                }
            }
        }
        return new Result(columns, problems, nearest, List.copyOf(cut), List.copyOf(fill));
    }

    /** Collects what has to be cleared above the floor, or says why it can't be. */
    private static Problem above(Ground ground, int x, int floorY, int z, int height, List<Cell> cut) {
        for (int dy = 0; dy < Math.max(height, TREE_HEIGHT); dy++) {
            Kind kind = ground.kind(x, floorY + dy, z);
            if (dy >= height && kind != Kind.TREE) {
                continue; // above the building only leftover treetops matter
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
                    if (dy >= MAX_RISE) {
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
    private static Problem below(Ground ground, int x, int floorY, int z, List<Cell> fill) {
        if (ground.kind(x, floorY - 1, z) == Kind.PROTECTED) {
            return Problem.BUILT_ON; // don't pave over a chest
        }
        List<Cell> gap = new ArrayList<>();
        for (int depth = 1; depth <= MAX_DIP + 1; depth++) {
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
