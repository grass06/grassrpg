package dev.minigame.world;

import java.util.List;
import java.util.function.ToDoubleFunction;

/** Cuts a world into realms of about the same size with crooked borders, for the Nether and the End. */
final class Patchwork {

    private static final double BLEND = 60;

    /**
     * @param place  tells apart two stretches of the same realm
     * @param near   the realms with a say here
     * @param shares how much of a say each has, 1 in all
     */
    record Spot(Realm realm, int place, Realm[] near, double[] shares) {

        /** Something every realm has its own idea of, running smoothly from one into the next. */
        double blend(ToDoubleFunction<Realm> what) {
            double sum = 0;
            for (int i = 0; i < near.length; i++) {
                if (shares[i] > 0) {
                    sum += shares[i] * what.applyAsDouble(near[i]);
                }
            }
            return sum;
        }
    }

    private final long seed;
    private final int cell;
    private final List<Realm> realms;
    private final Noise warpX;
    private final Noise warpZ;

    Patchwork(long seed, int cell, List<Realm> realms) {
        this.seed = seed;
        this.cell = cell;
        this.realms = realms;
        this.warpX = new Noise(seed + 1);
        this.warpZ = new Noise(seed + 2);
    }

    Spot at(int x, int z) {
        double wx = x + cell * 0.22 * warpX.layered(x / 120.0, z / 120.0, 2);
        double wz = z + cell * 0.22 * warpZ.layered(x / 120.0, z / 120.0, 2);
        int cx = (int) Math.floor(wx / cell);
        int cz = (int) Math.floor(wz / cell);
        Realm[] near = new Realm[9];
        double[] dist = new double[9];
        int best = 0;
        long which = 0;
        for (int i = 0; i < 9; i++) {
            int gx = cx + i / 3 - 1;
            int gz = cz + i % 3 - 1;
            long h = Land.hash(seed, gx, gz);
            near[i] = realms.get((int) Math.floorMod(h >>> 33, (long) realms.size()));
            dist[i] = Math.hypot(wx - (gx + 0.15 + 0.7 * (h & 0xFFFF) / 65535.0) * cell, wz - (gz + 0.15 + 0.7 * (h >>> 16 & 0xFFFF) / 65535.0) * cell);
            if (i == 0 || dist[i] < dist[best]) {
                best = i;
                which = h;
            }
        }
        double total = 0;
        double closest = dist[best];
        for (int i = 0; i < 9; i++) {
            double w = Math.max(0, 1 - (dist[i] - closest) / BLEND);
            dist[i] = w * w;
            total += dist[i];
        }
        for (int i = 0; i < 9; i++) {
            dist[i] /= total;
        }
        return new Spot(near[best], (int) (which >>> 40), near, dist);
    }
}
