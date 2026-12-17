package dev.minigame.world;

import java.util.List;

/** The lie of the End: the dragon's island in the middle, a wide gulf, and beyond it islands without number. */
final class Voids implements Ground {

    /** Where the outer islands begin. */
    static final int OUTER = 720;
    static final int NONE = Integer.MIN_VALUE;

    /** A column's two possible islands, one above the other; {@link #NONE} where there's none. */
    record Column(Realm realm, int place, int top, int bottom, int highTop, int highBottom) {
    }

    private final Patchwork realms;
    private final Noise lumps;
    private final Noise small;
    private final Noise hills;
    private final Noise level;

    Voids(long seed) {
        realms = new Patchwork(seed + 51, 380, List.of(Realm.CHORUSGARDENS, Realm.DUSKFLATS, Realm.SHARDS, Realm.CRYSTALREACH));
        lumps = new Noise(seed + 52);
        small = new Noise(seed + 53);
        hills = new Noise(seed + 54);
        level = new Noise(seed + 55);
    }

    Column column(int x, int z) {
        double r = Math.hypot(x, z);
        double n = hills.layered(x / 48.0, z / 48.0, 3);
        if (r < 160) {
            double edge = 96 + 14 * lumps.layered(x / 40.0, z / 40.0, 2);
            double in = 1 - r / edge;
            if (in <= 0) {
                return new Column(Realm.VOIDHEART, 0, NONE, 0, NONE, 0);
            }
            double rim = Math.min(1, in * 5);
            int top = (int) Math.round(57 + 5 * Math.sqrt(rim) + 3 * n * Math.min(1, r / 30));
            return new Column(Realm.VOIDHEART, 0, top, (int) Math.round(top - 3 - 42 * Math.pow(in, 0.7) - 5 * Math.abs(n)), NONE, 0);
        }
        if (r < OUTER) {
            return new Column(Realm.VOIDHEART, 0, NONE, 0, NONE, 0);
        }
        Patchwork.Spot s = realms.at(x, z);
        double start = Land.smooth(OUTER, OUTER + 90, r);
        double lump = lumps.layered(x / 120.0, z / 120.0, 3) + s.blend(q -> switch (q) {
            case CHORUSGARDENS -> 0.12;
            case DUSKFLATS -> 0.2;
            case CRYSTALREACH -> 0.05;
            default -> -0.16;
        }) - 0.6 * (1 - start);
        int top = NONE;
        int bottom = 0;
        if (lump > 0) {
            double rim = Math.min(1, lump * 9);
            double rolling = s.blend(q -> q == Realm.DUSKFLATS ? 2 : q == Realm.CRYSTALREACH ? 11 : 7);
            top = (int) Math.round(58 + 14 * level.at(x / 400.0, z / 400.0) + 4 * Math.sqrt(rim) + rolling * n * rim);
            bottom = (int) Math.round(top - 2 - 55 * lump - 5 * Math.abs(n) * rim);
        }
        double high = small.layered(x / 34.0, z / 34.0, 2) - s.blend(q -> q == Realm.SHARDS ? 0.2 : 0.42) - 0.6 * (1 - start);
        int highTop = NONE;
        int highBottom = 0;
        if (high > 0) {
            highTop = (int) Math.round(96 + 16 * level.at(x / 90.0 + 70, z / 90.0));
            highBottom = (int) Math.round(highTop - 1 - 26 * high);
        }
        return new Column(s.realm(), s.place(), top, bottom, highTop, highBottom);
    }

    @Override
    public Realm realmAt(int x, int z) {
        return Math.hypot(x, z) < OUTER ? Realm.VOIDHEART : realms.at(x, z).realm();
    }

    int placeAt(int x, int z) {
        return Math.hypot(x, z) < OUTER ? 0 : realms.at(x, z).place();
    }

    @Override
    public int heightAt(int x, int z) {
        Column c = column(x, z);
        return c.top == NONE ? 50 : c.top;
    }

    @Override
    public boolean bears(Sites.Kind kind, int x, int z) {
        Column c = column(x, z);
        return c.highTop == NONE && (kind == Sites.Kind.VOID_SHIP || c.top != NONE && c.top - c.bottom > 5);
    }

    @Override
    public int clearance() {
        return OUTER + 60;
    }
}
