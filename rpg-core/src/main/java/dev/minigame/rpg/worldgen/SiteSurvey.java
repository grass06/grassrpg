package dev.minigame.rpg.worldgen;

/**
 * Checks that a building site is flat: every column of the footprint has ground right at floor level
 * and nothing standing in the space the building will fill. When it isn't, the result says how many
 * spots are off and where the nearest one is, so the player can level it.
 */
public final class SiteSurvey {

    /** The blocks of the site. */
    public interface Ground {
        /** True if the block can hold a building up. */
        boolean solid(int x, int y, int z);

        /** True if the block is empty or something a building may simply replace, like tall grass. */
        boolean clear(int x, int y, int z);
    }

    public enum Problem {
        /** No ground at floor level. */
        HOLE,
        /** Something (a rise, a tree, a wall) is in the way. */
        BLOCKED
    }

    /** An uneven column. */
    public record Spot(int x, int z, Problem problem) {
    }

    /** @param nearest the uneven column closest to the centre, or null if the site is flat */
    public record Result(int columns, int uneven, Spot nearest) {
        public boolean flat() {
            return uneven == 0;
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
        int uneven = 0;
        Spot nearest = null;
        long nearestD = Long.MAX_VALUE;
        for (int dx = -halfX; dx <= halfX; dx++) {
            for (int dz = -halfZ; dz <= halfZ; dz++) {
                if (Math.abs(dx) <= oldHalfX && Math.abs(dz) <= oldHalfZ) {
                    continue;
                }
                columns++;
                Problem p = problemAt(ground, centreX + dx, floorY, centreZ + dz, height);
                if (p == null) {
                    continue;
                }
                uneven++;
                long d = (long) dx * dx + (long) dz * dz;
                if (d < nearestD) {
                    nearestD = d;
                    nearest = new Spot(centreX + dx, centreZ + dz, p);
                }
            }
        }
        return new Result(columns, uneven, nearest);
    }

    private static Problem problemAt(Ground ground, int x, int floorY, int z, int height) {
        if (!ground.solid(x, floorY - 1, z)) {
            return Problem.HOLE;
        }
        for (int y = 0; y < height; y++) {
            if (!ground.clear(x, floorY + y, z)) {
                return Problem.BLOCKED;
            }
        }
        return null;
    }
}
