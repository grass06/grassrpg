package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CityLayout.Cell;

import java.util.Arrays;
import java.util.function.Function;

/**
 * The height a city's ground should have everywhere, so that all of it hangs together. It keeps to
 * the natural land where that's gentle, and where it isn't runs a slope of at most one block in two:
 * drops are built up and steep rises dug away. Heights that are given, such as the castle's, stay.
 */
public final class Grade {

    private static final double SLOPE = 0.5;

    private final int reachX;
    private final int reachZ;
    private final double[] height;

    /**
     * @param fixed   height of ground that stays as it is, null where it may change
     * @param natural height of the land now, null where it's unknown
     */
    public Grade(int reachX, int reachZ, Function<Cell, Integer> fixed, Function<Cell, Integer> natural) {
        this.reachX = reachX;
        this.reachZ = reachZ;
        int size = (2 * reachX + 1) * (2 * reachZ + 1);
        Integer[] given = new Integer[size];
        double[] ceiling = new double[size]; // the highest that can still be reached from fixed ground
        for (int x = -reachX; x <= reachX; x++) {
            for (int z = -reachZ; z <= reachZ; z++) {
                given[index(x, z)] = fixed.apply(new Cell(x, z));
            }
        }
        for (int i = 0; i < size; i++) {
            ceiling[i] = given[i] == null ? Double.POSITIVE_INFINITY : given[i];
        }
        spread(ceiling, SLOPE);
        double[] up = new double[size]; // negated, so that spreading the lowest finds the highest
        for (int x = -reachX; x <= reachX; x++) {
            for (int z = -reachZ; z <= reachZ; z++) {
                int i = index(x, z);
                Integer land = given[i] != null ? given[i] : natural.apply(new Cell(x, z));
                up[i] = land == null ? Double.POSITIVE_INFINITY : given[i] != null ? -land : -Math.min(land, ceiling[i]);
            }
        }
        spread(up, SLOPE);
        this.height = Arrays.stream(up).map(v -> -v).toArray();
        for (int i = 0; i < size; i++) {
            if (given[i] != null) {
                height[i] = given[i];
            }
        }
    }

    /** The height at a spot, or null if nothing is known anywhere. */
    public Integer at(Cell c) {
        double h = height[index(c.x(), c.z())];
        return Double.isInfinite(h) ? null : (int) Math.round(h);
    }

    private int index(int x, int z) {
        return (x + reachX) * (2 * reachZ + 1) + z + reachZ;
    }

    /** Lowers every value to at most that of any neighbour plus {@code step}, in two sweeps. */
    private void spread(double[] v, double step) {
        for (int x = -reachX; x <= reachX; x++) {
            for (int z = -reachZ; z <= reachZ; z++) {
                relax(v, x, z, -1, step);
            }
        }
        for (int x = reachX; x >= -reachX; x--) {
            for (int z = reachZ; z >= -reachZ; z--) {
                relax(v, x, z, 1, step);
            }
        }
    }

    private void relax(double[] v, int x, int z, int d, double step) {
        int i = index(x, z);
        if (Math.abs(x + d) <= reachX) {
            v[i] = Math.min(v[i], v[index(x + d, z)] + step);
        }
        if (Math.abs(z + d) <= reachZ) {
            v[i] = Math.min(v[i], v[index(x, z + d)] + step);
        }
    }
}
