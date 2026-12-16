package dev.minigame.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The lie of the land, worked out from nothing but the seed and a position. The world is a patchwork
 * of realms about {@value #CELL} blocks across: the Heartlands around the origin, mild country in the
 * ring around those, then wilder, and the harsh realms beyond. Every ring goes through its whole list
 * of realms, so no seed leaves one out. Rivers run through all of it, seas lie further out, and four
 * roads lead away from the plaza in the middle.
 */
public final class Land {

    /** Water stands up to and including this height. */
    public static final int WATER = 62;
    /** The plaza's floor. */
    public static final int PLAZA_Y = 70;
    static final int PLAZA_RADIUS = 15;
    static final int CELL = 720;
    /** Lava in a volcano's crater stands up to and including this height. */
    static final int CRATER_LAVA = 146;
    /** How far the roads lead from the plaza. */
    static final int ROAD_LENGTH = 1000;

    private static final double WARP = 170;
    private static final double JITTER = 0.6;
    private static final double BLEND = 170;
    private static final double VOLCANO = 190;
    private static final double CRATER = 24;
    private static final double RIVER = 0.02;
    private static final double VALLEY = 0.1;

    private static final List<Realm> MILD = List.of(Realm.GREENWOOD, Realm.VELD, Realm.BLOOMVALE, Realm.LAKELANDS, Realm.HIGHLANDS);
    private static final List<Realm> WILD = List.of(Realm.ELDERWOOD, Realm.DUNES, Realm.MISTFEN, Realm.JUNGLE, Realm.SKYLANDS, Realm.HIGHLANDS);
    private static final List<Realm> HARSH = List.of(Realm.FROSTSPIRE, Realm.ASHLANDS, Realm.GLOOMWOOD, Realm.REDROCK, Realm.ELDERWOOD,
            Realm.FROSTSPIRE, Realm.SKYLANDS, Realm.REDROCK, Realm.ASHLANDS, Realm.JUNGLE, Realm.DUNES);

    /** The underground country a cave can open into. */
    enum Below { PLAIN, LUSH, DRIPSTONE, DEEP_DARK }

    /**
     * One column of the world.
     *
     * @param height  the topmost block of solid ground
     * @param realm   the realm it's in; {@link Realm#SEA} out at sea
     * @param place   tells apart two stretches of the same realm
     * @param biome   the biome's key
     * @param isleTop the top of the floating island above, or {@link Integer#MIN_VALUE} if there's none
     * @param crater  true inside a volcano, where lava stands
     * @param wet     true for river beds, lake beds and the sea
     * @param open    true if caves may break the surface here
     */
    record Column(int x, int z, int height, Realm realm, int place, String biome, int isleTop, int isleBottom, boolean crater,
                  boolean wet, boolean open, Below below) {
        boolean isle() {
            return isleTop != Integer.MIN_VALUE;
        }
    }

    private final long seed;
    private final Noise warpX;
    private final Noise warpZ;
    private final Noise broad;
    private final Noise hills;
    private final Noise detail;
    private final Noise peaks;
    private final Noise river;
    private final Noise sea;
    private final Noise variety;
    private final Noise isles;
    private final Noise road;
    private final Noise under;
    private final Map<Integer, List<Realm>> rings = new ConcurrentHashMap<>();
    private final ThreadLocal<Column[]> recent = ThreadLocal.withInitial(() -> new Column[4096]);

    public Land(long seed) {
        this.seed = seed;
        Random r = new Random(seed);
        warpX = new Noise(r.nextLong());
        warpZ = new Noise(r.nextLong());
        broad = new Noise(r.nextLong());
        hills = new Noise(r.nextLong());
        detail = new Noise(r.nextLong());
        peaks = new Noise(r.nextLong());
        river = new Noise(r.nextLong());
        sea = new Noise(r.nextLong());
        variety = new Noise(r.nextLong());
        isles = new Noise(r.nextLong());
        road = new Noise(r.nextLong());
        under = new Noise(r.nextLong());
    }

    static double smooth(double from, double to, double v) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static long hash(long seed, int x, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    /** The realm of a cell of the patchwork: each ring of cells works its way through a shuffled list. */
    Realm realm(int cx, int cz) {
        int ring = Math.max(Math.abs(cx), Math.abs(cz));
        if (ring == 0) {
            return Realm.HEARTLANDS;
        }
        List<Realm> list = rings.computeIfAbsent(ring, n -> {
            List<Realm> all = new ArrayList<>(n == 1 ? MILD : n == 2 ? WILD : HARSH);
            Collections.shuffle(all, new Random(seed * 31 + n));
            return List.copyOf(all);
        });
        int along; // counts clockwise around the ring
        if (cz == -ring && cx < ring) {
            along = cx + ring;
        } else if (cx == ring && cz < ring) {
            along = 2 * ring + cz + ring;
        } else if (cz == ring && cx > -ring) {
            along = 4 * ring + ring - cx;
        } else {
            along = 6 * ring + ring - cz;
        }
        return list.get(along % list.size());
    }

    public Realm realmAt(int x, int z) {
        return column(x, z).realm();
    }

    /** Tells stretches of the same realm apart, for giving them names. */
    public int placeAt(int x, int z) {
        return column(x, z).place();
    }

    public int heightAt(int x, int z) {
        return column(x, z).height();
    }

    public String biomeAt(int x, int z) {
        return column(x, z).biome();
    }

    Column column(int x, int z) {
        Column[] cache = recent.get();
        int slot = (x & 63) << 6 | z & 63;
        Column c = cache[slot];
        if (c == null || c.x != x || c.z != z) {
            c = work(x, z);
            cache[slot] = c;
        }
        return c;
    }

    private Column work(int x, int z) {
        double fromHome = Math.hypot(x, z);
        double calm = smooth(60, 420, fromHome);
        double wx = x + calm * WARP * warpX.layered(x / 340.0, z / 340.0, 3);
        double wz = z + calm * WARP * warpZ.layered(x / 340.0, z / 340.0, 3);

        // The nearest realms, each with a say in the height that fades towards its border.
        int row = (int) Math.floor(wz / CELL + 0.5);
        int[] gx = new int[9];
        int[] gz = new int[9];
        double[] dist = new double[9];
        double best = Double.MAX_VALUE;
        int nearest = 4;
        for (int i = 0; i < 9; i++) {
            gz[i] = row + i % 3 - 1;
            double shift = (gz[i] & 1) * 0.5; // every other row is moved half a cell, so borders don't line up
            gx[i] = (int) Math.floor(wx / CELL - shift + 0.5) + i / 3 - 1;
            long h = hash(seed, gx[i], gz[i]);
            boolean home = gx[i] == 0 && gz[i] == 0;
            double sx = (gx[i] + shift + (home ? 0 : ((h & 0xFFFF) / 65535.0 - 0.5) * JITTER)) * CELL;
            double sz = (gz[i] + (home ? 0 : ((h >>> 16 & 0xFFFF) / 65535.0 - 0.5) * JITTER)) * CELL;
            dist[i] = Math.hypot(wx - sx, wz - sz) - (home ? 120 : 0);
            if (dist[i] < best) {
                best = dist[i];
                nearest = i;
            }
        }
        double n1 = broad.layered(x / 420.0, z / 420.0, 2);
        double n2 = hills.layered(x / 130.0, z / 130.0, 3);
        double n3 = detail.at(x / 28.0, z / 28.0);
        double ridge = 1 - Math.min(1, Math.abs(peaks.layered(x / 330.0, z / 330.0, 4)) * 1.9);
        double height = 0;
        double total = 0;
        double skyShare = 0;
        double fire = 0;
        for (int i = 0; i < 9; i++) {
            double w = 1 - (dist[i] - best) / BLEND;
            if (w <= 0) {
                continue;
            }
            w *= w;
            Realm r = realm(gx[i], gz[i]);
            height += w * shape(r, x, z, n1, n2, n3, ridge, dist[i]);
            total += w;
            if (r == Realm.SKYLANDS) {
                skyShare += w;
            } else if (r == Realm.ASHLANDS) {
                fire = Math.max(fire, smooth(VOLCANO + 60, VOLCANO, dist[i]));
            }
        }
        height /= total;
        Realm realm = realm(gx[nearest], gz[nearest]);
        int place = (int) (hash(seed + 7, gx[nearest], gz[nearest]) >>> 8);
        boolean crater = realm == Realm.ASHLANDS && best < CRATER;

        double out = sea.layered(x / 1400.0, z / 1400.0, 3);
        double drowned = smooth(-0.24, -0.4, out) * smooth(950, 1300, fromHome) * (1 - fire);
        height = mix(height, 40 + 7 * n2, drowned);

        double flow = Math.abs(river.layered(x / 780.0, z / 780.0, 2)) + 0.3 * (1 - smooth(90, 230, fromHome)) + 0.3 * fire + 0.15 * drowned;
        boolean bed = false;
        if (flow < RIVER) {
            double at = flow / RIVER;
            height = Math.min(height, 56 + 6.4 * at * at);
            bed = height < WATER;
        } else if (flow < VALLEY && height > WATER + 1) {
            height = mix(WATER + 1, height, smooth(RIVER, VALLEY, flow));
        }
        // The plaza is level, and the land runs up to it gently.
        height = mix(PLAZA_Y, height, smooth(PLAZA_RADIUS + 8, 90, fromHome));

        int top = (int) Math.round(height);
        boolean wet = top < WATER && !crater;
        boolean atSea = drowned > 0.5 && top < WATER;
        double v = variety.layered(x / 170.0, z / 170.0, 2);
        String biome = wet ? waterBiome(realm, atSea, top, bed)
                : drowned > 0.2 && top <= WATER + 2 ? cold(realm) ? "snowy_beach" : "beach" : biome(realm, top, v, fromHome);

        int isleTop = Integer.MIN_VALUE;
        int isleBottom = 0;
        if (skyShare > 0 && !atSea) {
            double lump = isles.layered(x / 75.0, z / 75.0, 3) - 0.16 - 0.5 * (1 - skyShare / total);
            if (lump > 0) {
                isleTop = (int) Math.round(138 + 14 * isles.at(x / 310.0 + 50, z / 310.0) + 4 * n2 * Math.min(1, lump * 6));
                isleBottom = (int) Math.round(isleTop - 2 - 60 * lump - 4 * Math.abs(n3) * Math.min(1, lump * 8));
            }
        }
        double u = under.layered(x / 240.0, z / 240.0, 2);
        Below below = u > 0.34 ? Below.LUSH : u < -0.38 ? Below.DRIPSTONE : Math.abs(u) < 0.035 ? Below.DEEP_DARK : Below.PLAIN;
        boolean open = fromHome > 160 && flow > VALLEY && top > WATER + 4 && fire == 0 && under.at(x / 90.0 + 300, z / 90.0) > 0.3;
        return new Column(x, z, top, atSea ? Realm.SEA : realm, atSea ? 0 : place, biome, isleTop, isleBottom, crater, wet, open, below);
    }

    private double shape(Realm realm, int x, int z, double n1, double n2, double n3, double ridge, double fromMiddle) {
        return switch (realm) {
            case HEARTLANDS -> 70 + 3.5 * n1 + 2.5 * n2;
            case GREENWOOD -> 72 + 6 * n1 + 5 * n2 + 0.5 * n3;
            case VELD -> 71 + 4 * n1 + 2.5 * n2;
            case BLOOMVALE -> 78 + 9 * n1 + 9 * n2;
            case LAKELANDS -> 65.5 + 3 * n1 + 9 * n2;
            case HIGHLANDS -> 80 + 8 * n1 + 62 * ridge * ridge + 5 * n2 + n3;
            case ELDERWOOD -> 73 + 6 * n1 + 5 * n2 + 0.5 * n3;
            case DUNES -> 70 + 3 * n1 + 11 * Math.pow(1 - Math.abs(hills.at(x / 70.0 + z / 190.0, z / 60.0)), 3);
            case MISTFEN -> 62.6 + 1.2 * n1 + 2.6 * n2 + 0.6 * n3;
            case JUNGLE -> 75 + 9 * n1 + 10 * n2 + n3;
            case SKYLANDS -> 72 + 5 * n1 + 5 * n2;
            case FROSTSPIRE -> 84 + 8 * n1 + 118 * Math.pow(ridge, 3) + 6 * n2 + 1.5 * n3;
            case ASHLANDS -> volcano(76 + 7 * n1 + 7 * n2 + 2 * n3, fromMiddle, n3);
            case GLOOMWOOD -> 74 + 5 * n1 + 5 * n2;
            case REDROCK -> 69 + 3 * n2 + 15 * smooth(0.02, 0.09, n1 * 0.6 + n2 * 0.5) + 16 * smooth(0.22, 0.28, n1 * 0.6 + n2 * 0.5)
                    + 14 * smooth(0.42, 0.47, n1 * 0.6 + n2 * 0.5);
            case SEA -> 40;
        };
    }

    private static double volcano(double land, double r, double n3) {
        if (r >= VOLCANO) {
            return land;
        }
        if (r < CRATER) {
            return CRATER_LAVA - 8;
        }
        double cone = 76 + 100 * Math.pow(1 - r / VOLCANO, 1.5) + 3 * n3 * smooth(40, 80, r);
        return Math.max(mix(cone, land, smooth(90, VOLCANO, r)), cone);
    }

    private static boolean cold(Realm realm) {
        return realm == Realm.FROSTSPIRE;
    }

    private static String waterBiome(Realm realm, boolean atSea, int bottom, boolean bed) {
        if (atSea) {
            boolean deep = bottom < 44;
            return cold(realm) ? deep ? "deep_frozen_ocean" : "frozen_ocean"
                    : realm == Realm.JUNGLE || realm == Realm.DUNES ? deep ? "deep_lukewarm_ocean" : "warm_ocean" : deep ? "deep_ocean" : "ocean";
        }
        return realm == Realm.MISTFEN && !bed ? "swamp" : cold(realm) ? "frozen_river" : "river";
    }

    private static String biome(Realm realm, int y, double v, double fromHome) {
        return switch (realm) {
            case HEARTLANDS -> fromHome < 110 ? "meadow" : v > 0.34 ? "flower_forest" : v > 0.12 ? "meadow" : v > -0.3 ? "plains"
                    : v > -0.42 ? "sunflower_plains" : "birch_forest";
            case GREENWOOD -> v > 0.25 ? "birch_forest" : v > -0.25 ? "forest" : v > -0.4 ? "flower_forest" : "old_growth_birch_forest";
            case VELD -> v > 0.3 ? "plains" : "savanna";
            case BLOOMVALE -> v > 0.22 ? "meadow" : "cherry_grove";
            case LAKELANDS -> v > 0.2 ? "taiga" : v > -0.15 ? "plains" : "forest";
            case HIGHLANDS -> y > 128 ? "stony_peaks" : y > 104 ? "windswept_hills" : v > 0 ? "windswept_forest" : "taiga";
            case ELDERWOOD -> v > 0.28 ? "old_growth_spruce_taiga" : "dark_forest";
            case DUNES -> "desert";
            case MISTFEN -> v > 0.2 ? "mangrove_swamp" : "swamp";
            case JUNGLE -> v > 0.3 ? "bamboo_jungle" : v < -0.3 ? "sparse_jungle" : "jungle";
            case SKYLANDS -> v > 0.15 ? "flower_forest" : "meadow";
            case FROSTSPIRE -> y > 150 ? v > 0 ? "jagged_peaks" : "frozen_peaks" : y > 112 ? v > 0 ? "grove" : "snowy_slopes"
                    : v > 0.28 ? "ice_spikes" : v > -0.1 ? "snowy_taiga" : "snowy_plains";
            case ASHLANDS -> "badlands";
            case GLOOMWOOD -> "pale_garden";
            case REDROCK -> y > 92 && v > 0 ? "wooded_badlands" : "badlands";
            case SEA -> "ocean";
        };
    }

    /** Every biome {@link Column#biome} can name. */
    static List<String> biomes() {
        return List.of("meadow", "flower_forest", "plains", "sunflower_plains", "birch_forest", "forest", "old_growth_birch_forest", "savanna",
                "cherry_grove", "taiga", "stony_peaks", "windswept_hills", "windswept_forest", "old_growth_spruce_taiga", "dark_forest", "desert",
                "mangrove_swamp", "swamp", "bamboo_jungle", "sparse_jungle", "jungle", "jagged_peaks", "frozen_peaks", "grove", "snowy_slopes",
                "ice_spikes", "snowy_taiga", "snowy_plains", "badlands", "pale_garden", "wooded_badlands", "ocean", "deep_ocean", "frozen_ocean",
                "deep_frozen_ocean", "warm_ocean", "deep_lukewarm_ocean", "river", "frozen_river", "beach", "snowy_beach",
                "lush_caves", "dripstone_caves", "deep_dark");
    }

    /**
     * How far a block lies from the middle of the nearest road, sideways and with a sign, or
     * {@link Double#MAX_VALUE} if no road comes near. {@code along} of the lamps is worked out with
     * {@link #roadAlong}.
     */
    double road(int x, int z) {
        double best = Double.MAX_VALUE;
        for (int way = 0; way < 4; way++) {
            int along = along(way, x, z);
            if (along < PLAZA_RADIUS - 1 || along > ROAD_LENGTH) {
                continue;
            }
            double side = (way < 2 ? z : x) - bend(way, along);
            if (Math.abs(side) < 6 && Math.abs(side) < Math.abs(best)) {
                best = side;
            }
        }
        return best;
    }

    /** How far along its road a block beside one is. */
    int roadAlong(int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z));
    }

    private static int along(int way, int x, int z) {
        return switch (way) {
            case 0 -> x;
            case 1 -> -x;
            case 2 -> z;
            default -> -z;
        };
    }

    private double bend(int way, int along) {
        return 60 * smooth(30, 200, along) * road.layered(along / 230.0, way * 19.5 + 0.5, 2);
    }
}
