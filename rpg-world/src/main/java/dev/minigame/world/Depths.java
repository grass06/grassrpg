package dev.minigame.world;

import java.util.List;

/**
 * The lie of the Nether: one cavern without end between a floor and a roof, with lava standing in the
 * low parts, great pillars, and realms with a character of their own.
 */
final class Depths implements Ground {

    /** Lava stands up to and including this height. */
    static final int LAVA = 31;
    static final int ROOF = 127;

    /**
     * @param floor  how high the floor is, give or take what {@link NetherGenerator} adds to it
     * @param roof   how low the roof comes
     * @param pillar how close to the heart of a pillar; from 0.7 up there's one
     */
    record Column(Realm realm, int place, double floor, double roof, double pillar) {
    }

    private final Patchwork realms;
    private final Noise broad;
    private final Noise hills;
    private final Noise fine;
    private final Noise roof;
    private final Noise pillars;

    Depths(long seed) {
        realms = new Patchwork(seed + 31, 250, List.of(Realm.CINDERFIELDS, Realm.SOULVALE, Realm.CRIMSONWOOD, Realm.WARPWOOD, Realm.BLACKDELTA));
        broad = new Noise(seed + 32);
        hills = new Noise(seed + 33);
        fine = new Noise(seed + 34);
        roof = new Noise(seed + 35);
        pillars = new Noise(seed + 36);
    }

    Column column(int x, int z) {
        Patchwork.Spot s = realms.at(x, z);
        double n1 = broad.layered(x / 150.0, z / 150.0, 2);
        double n2 = hills.layered(x / 52.0, z / 52.0, 2);
        double n3 = fine.at(x / 13.0, z / 13.0);
        double c = roof.layered(x / 90.0, z / 90.0, 3);
        double floor = s.blend(r -> switch (r) {
            case SOULVALE -> 38 + 7 * n1 + 4 * n2;
            case CRIMSONWOOD -> 47 + 16 * n1 + 5 * Math.round(n2 * 2) + n3;
            case WARPWOOD -> 45 + 22 * n1 + 7 * n2;
            case BLACKDELTA -> 33 + 10 * n1 + 5 * Math.round(n2 * 2.5) + 3 * n3;
            default -> 39 + 20 * n1 + 8 * n2 + n3;
        });
        double top = s.blend(r -> switch (r) {
            case SOULVALE -> 116 + 8 * c;
            case CRIMSONWOOD -> 98 + 14 * c;
            case WARPWOOD -> 108 + 14 * c;
            case BLACKDELTA -> 94 + 22 * c - 4 * Math.abs(n3);
            default -> 102 + 22 * c;
        });
        return new Column(s.realm(), s.place(), floor, Math.max(top, floor + 14), pillars.layered(x / 46.0, z / 46.0, 2));
    }

    @Override
    public Realm realmAt(int x, int z) {
        return realms.at(x, z).realm();
    }

    int placeAt(int x, int z) {
        return realms.at(x, z).place();
    }

    @Override
    public int heightAt(int x, int z) {
        return (int) Math.round(column(x, z).floor);
    }

    @Override
    public boolean bears(Sites.Kind kind, int x, int z) {
        Column c = column(x, z);
        return c.floor > LAVA + 1 && c.roof - c.floor > 36 && c.pillar < 0.4;
    }

    @Override
    public int clearance() {
        return 90;
    }
}
