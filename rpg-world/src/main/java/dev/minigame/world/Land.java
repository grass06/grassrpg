package dev.minigame.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The lie of the land, worked out from nothing but the seed and a position. The world is a patchwork
 * of realms about {@value #CELL} blocks across: the Heartlands around the origin, mild country in the
 * ring around those, then wilder, and the harsh realms beyond. One side of the world is cold and the
 * other hot, and the two never meet. Rivers run through all but the hot realms, where they dry up
 * at the border; what runs through the Ashlands is lava. Seas lie further out, and four roads lead
 * away from the plaza in the middle.
 */
public final class Land implements Ground {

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
    private static final double LAVA_RIVER = 0.016;
    private static final double LAVA_VALLEY = 0.07;

    /** What lies where: in the first ring, in the second, and in all those beyond. */
    private static final Map<Climate, List<Realm>> NEAR = Map.of(
            Climate.COLD, List.of(Realm.GREENWOOD, Realm.LAKELANDS, Realm.HIGHLANDS),
            Climate.MILD, List.of(Realm.GREENWOOD, Realm.BLOOMVALE, Realm.LAKELANDS),
            Climate.HOT, List.of(Realm.VELD, Realm.BLOOMVALE));
    private static final Map<Climate, List<Realm>> WILD = Map.of(
            Climate.COLD, List.of(Realm.HIGHLANDS, Realm.LAKELANDS, Realm.ELDERWOOD),
            Climate.MILD, List.of(Realm.ELDERWOOD, Realm.MISTFEN, Realm.SKYLANDS),
            Climate.HOT, List.of(Realm.DUNES, Realm.JUNGLE, Realm.DUNES));
    private static final Map<Climate, List<Realm>> HARSH = Map.of(
            Climate.COLD, List.of(Realm.FROSTSPIRE, Realm.FROSTPINE, Realm.HIGHLANDS, Realm.FROSTSPIRE, Realm.FROSTPINE),
            Climate.MILD, List.of(Realm.GLOOMWOOD, Realm.ELDERWOOD, Realm.SKYLANDS, Realm.GLOOMWOOD, Realm.ELDERWOOD, Realm.MISTFEN, Realm.BLOOMVALE),
            Climate.HOT, List.of(Realm.ASHLANDS, Realm.REDROCK, Realm.DUNES, Realm.JUNGLE));
    /** How far the cold and the hot country reach to either side of their middle, in radians. */
    private static final double COLD_SIDE = 0.9;
    private static final double HOT_SIDE = 1.1;
    /** The climates lie a little further round the world with every ring, so no road leads through just one. */
    private static final double SWIRL = 0.2;

    private enum Climate { COLD, MILD, HOT }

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
     * @param lava    true in the bed of a river of lava, which stands as high as water does elsewhere
     * @param wet     true for river beds, lake beds and the sea
     * @param open    true where nothing is built. Caves used to break the surface here; they don't any more, but where
     *                buildings stand on maps already made depends on it
     */
    record Column(int x, int z, int height, Realm realm, int place, String biome, int isleTop, int isleBottom, boolean crater,
                  boolean lava, boolean wet, boolean open, Below below) {
        boolean isle() {
            return isleTop != Integer.MIN_VALUE;
        }
    }

    private final long seed;
    /** Which way the cold country lies. */
    private final double north;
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
    private final Map<Integer, Realm[]> rings = new ConcurrentHashMap<>();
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
        north = r.nextDouble() * 2 * Math.PI;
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

    /**
     * The realm of a cell of the patchwork. Cold country lies to one side of the world and hot country to
     * the other, with mild country always in between; what's in each works its way through a shuffled list.
     */
    Realm realm(int cx, int cz) {
        int ring = Math.max(Math.abs(cx), Math.abs(cz));
        if (ring == 0) {
            return Realm.HEARTLANDS;
        }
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
        return rings.computeIfAbsent(ring, this::ring)[along];
    }

    private Realm[] ring(int ring) {
        Random r = new Random(seed * 31 + ring);
        Map<Climate, List<Realm>> lists = new EnumMap<>(Climate.class);
        for (Climate c : Climate.values()) {
            List<Realm> all = new ArrayList<>((ring == 1 ? NEAR : ring == 2 ? WILD : HARSH).get(c));
            Collections.shuffle(all, r);
            lists.put(c, all);
        }
        Realm[] out = new Realm[8 * ring];
        Map<Climate, Integer> used = new EnumMap<>(Climate.class);
        for (int i = 0; i < out.length; i++) {
            int step = i % (2 * ring);
            int[] at = switch (i / (2 * ring)) {
                case 0 -> new int[] {step - ring, -ring};
                case 1 -> new int[] {ring, step - ring};
                case 2 -> new int[] {ring - step, ring};
                default -> new int[] {-ring, ring - step};
            };
            double way = Math.atan2(at[1], at[0] + (at[1] & 1) * 0.5) - north - SWIRL * ring;
            double off = Math.abs(Math.IEEEremainder(way, 2 * Math.PI)); // 0 towards the cold, pi towards the heat
            Climate c = off < COLD_SIDE ? Climate.COLD : off > Math.PI - HOT_SIDE ? Climate.HOT : Climate.MILD;
            List<Realm> list = lists.get(c);
            out[i] = list.get((used.merge(c, 1, Integer::sum) - 1) % list.size());
        }
        return out;
    }

    @Override
    public Realm realmAt(int x, int z) {
        return column(x, z).realm();
    }

    /** Tells stretches of the same realm apart, for giving them names. */
    public int placeAt(int x, int z) {
        return column(x, z).place();
    }

    @Override
    public int heightAt(int x, int z) {
        return column(x, z).height();
    }

    public String biomeAt(int x, int z) {
        return column(x, z).biome();
    }

    @Override
    public boolean bears(Sites.Kind kind, int x, int z) {
        Column c = column(x, z);
        boolean sunk = kind == Sites.Kind.WRECK;
        return (c.wet == sunk || kind == Sites.Kind.WITCH_HUTS) && !c.crater && !c.lava && !c.open && !c.isle()
                && Math.abs(road(x, z)) >= 6 && !(sunk && c.height > 50);
    }

    /** Newcomers arrive in the middle. */
    @Override
    public int clearance() {
        return 270;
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
        double hotShare = 0;
        double ashShare = 0;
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
            }
            hotShare += r.hot() ? w : 0;
            if (r == Realm.ASHLANDS) {
                ashShare += w;
                fire = Math.max(fire, smooth(VOLCANO + 60, VOLCANO, dist[i]));
            }
        }
        height /= total;
        Realm realm = realm(gx[nearest], gz[nearest]);
        int place = (int) (hash(seed + 7, gx[nearest], gz[nearest]) >>> 8);
        boolean crater = realm == Realm.ASHLANDS && best < CRATER;

        double out = sea.layered(x / 1400.0, z / 1400.0, 3);
        // Wherever a hot realm is the nearest it has at least a quarter of the say, so this is 1 all over it.
        double dry = smooth(0.02, 0.24, hotShare / total);
        height = Math.max(height, WATER + 2 - 30 * (1 - dry));
        double drowned = smooth(-0.24, -0.4, out) * smooth(950, 1300, fromHome) * (1 - fire);
        height = mix(height, 40 + 7 * n2, drowned);

        double course = Math.abs(river.layered(x / 780.0, z / 780.0, 2));
        double flow = course + 0.3 * (1 - smooth(90, 230, fromHome)) + 0.3 * dry;
        // Close to the sea a river widens into a mouth that reaches it, even where it only runs by.
        double mouth = 0.11 * smooth(-0.1, -0.27, out) * smooth(950, 1300, fromHome);
        double banks = RIVER + mouth;
        double valley = VALLEY + mouth;
        boolean bed = false;
        if (flow < banks) {
            double at = flow / banks;
            height = Math.min(height, 56 + 6.4 * at * at);
            bed = height < WATER;
        } else if (flow < valley && height > WATER + 1) {
            height = mix(WATER + 1, height, smooth(banks, valley, flow));
        }
        double burn = course + 0.3 * (1 - smooth(0.6, 0.95, ashShare / total)) + 0.3 * fire + 0.3 * drowned;
        boolean lava = burn < LAVA_RIVER;
        if (lava) {
            height = Math.min(height, 57 + 5 * Math.pow(burn / LAVA_RIVER, 2));
        } else if (burn < LAVA_VALLEY && height > WATER + 1) {
            height = mix(WATER + 1, height, smooth(LAVA_RIVER, LAVA_VALLEY, burn));
        }
        // The plaza is level, and the land runs up to it gently.
        height = mix(PLAZA_Y, height, smooth(PLAZA_RADIUS + 8, 90, fromHome));

        int top = (int) Math.round(height);
        lava &= top < WATER;
        boolean wet = top < WATER && !crater && !lava;
        boolean atSea = wet && (drowned > 0.5 || realm.hot()); // the only water in a hot realm is its shore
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
        boolean open = fromHome > 160 && Math.min(flow - mouth, burn) > VALLEY && top > WATER + 4 && fire == 0 && under.at(x / 90.0 + 300, z / 90.0) > 0.3;
        return new Column(x, z, top, atSea ? Realm.SEA : realm, atSea ? 0 : place, biome, isleTop, isleBottom, crater, lava, wet, open, below);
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
            case FROSTPINE -> 74 + 6 * n1 + 6 * n2 + 0.5 * n3;
            case ASHLANDS -> volcano(76 + 7 * n1 + 7 * n2 + 2 * n3, fromMiddle, n3);
            case GLOOMWOOD -> 74 + 5 * n1 + 5 * n2;
            case REDROCK -> 69 + 3 * n2 + 15 * smooth(0.02, 0.09, n1 * 0.6 + n2 * 0.5) + 16 * smooth(0.22, 0.28, n1 * 0.6 + n2 * 0.5)
                    + 14 * smooth(0.42, 0.47, n1 * 0.6 + n2 * 0.5);
            default -> 40;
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
        return realm == Realm.FROSTSPIRE || realm == Realm.FROSTPINE;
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
            case FROSTPINE -> v > 0.32 ? "snowy_plains" : "snowy_taiga";
            case ASHLANDS -> "badlands";
            case GLOOMWOOD -> "pale_garden";
            case REDROCK -> y > 92 && v > 0 ? "wooded_badlands" : "badlands";
            default -> "ocean";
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
