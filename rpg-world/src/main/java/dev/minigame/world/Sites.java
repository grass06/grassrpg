package dev.minigame.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the world's buildings stand. The land is cut into squares with room for one each; which one it
 * is follows from the realm, and where it stands from the seed and the lie of the land, so the place is
 * known long before anybody goes there.
 */
public final class Sites {

    /** Chunks across a square. */
    static final int SQUARE = 14;
    private static final int TRIES = 10;
    /** One ship in this many has an elytra. */
    private static final int WINGED_SHIPS = 50;

    /**
     * What can stand somewhere. Offsets are in blocks from the middle of the site, before it's turned,
     * with the floor's top block at height 0 and the front towards +z.
     */
    public enum Kind {
        WINDMILL(11, 4, 6, 0, 1, 2, null, Realm.HEARTLANDS, Realm.VELD, Realm.LAKELANDS),
        PAGODA(12, 5, 8, 0, 2, 3, null, Realm.BLOOMVALE),
        CRYPT(6, 4, 4, 0, 1, 0, null, Realm.GREENWOOD, Realm.HIGHLANDS, Realm.BLOOMVALE, Realm.LAKELANDS, Realm.GLOOMWOOD),
        OLD_KEEP(13, 7, 7, 0, 1, 8, new int[] {-3, 7, -3}, Realm.GREENWOOD, Realm.HIGHLANDS, Realm.LAKELANDS, Realm.VELD),
        ELVEN_TREE(13, 7, 9, 0, 1, 7, new int[] {0, 11, 13}, Realm.ELDERWOOD),
        ELVEN_COURT(17, 8, 4, 0, 1, 0, new int[] {0, 3, -12}, Realm.ELDERWOOD),
        SAND_TOMB(16, 9, 6, 0, 1, 0, new int[] {0, 1, -5}, Realm.DUNES),
        PHARAOH_TOMB(20, 11, 3, 0, 1, 0, new int[] {0, 2, -7}, Realm.DUNES),
        OASIS(16, 8, 6, 0, 1, 8, new int[] {0, 1, -14}, Realm.DUNES),
        WITCH_HUTS(12, 5, 10, 0, 1, 3, new int[] {0, 5, -11}, Realm.MISTFEN),
        SUN_TEMPLE(16, 9, 10, 0, 13, 0, new int[] {0, 14, -3}, Realm.JUNGLE),
        WIND_SHRINE(13, 7, 9, 0, 2, 4, new int[] {0, 4, 0}, Realm.SKYLANDS),
        FROST_HALL(14, 8, 9, 0, 1, 0, new int[] {0, 2, -11}, Realm.FROSTSPIRE, Realm.FROSTPINE),
        EMBER_KEEP(17, 9, 7, 0, 1, 10, new int[] {0, 1, -3}, Realm.ASHLANDS),
        EMBER_THRONE(19, 10, 3, 0, 1, 2, new int[] {0, 5, -12}, Realm.ASHLANDS),
        HOLLOW_CHAPEL(15, 6, 9, 0, 1, 0, new int[] {0, 2, -10}, Realm.GLOOMWOOD),
        OUTLAW_TOWN(17, 6, 9, 0, 1, 5, new int[] {-12, 1, -9}, Realm.REDROCK),
        STAR_GATE(10, 6, 1, 0, 1, 7, null, Realm.GLOOMWOOD, Realm.FROSTSPIRE, Realm.REDROCK, Realm.ASHLANDS, Realm.DUNES),
        WRECK(11, 7, 1, 0, 1, 0, null, Realm.SEA),

        INFERNAL_KEEP(12, 14, 8, 0, 1, 4, new int[] {0, 1, -8}, Realm.CINDERFIELDS, Realm.BLACKDELTA),
        GILDED_HALL(13, 11, 8, 0, 1, 2, new int[] {0, 1, -9}, Realm.CRIMSONWOOD, Realm.WARPWOOD),
        SOUL_BONES(12, 9, 8, 0, 1, 0, new int[] {0, 1, 11}, Realm.SOULVALE),
        PURPUR_SPIRE(8, 8, 8, 0, 1, 1, new int[] {0, 20, -5}, Realm.CHORUSGARDENS, Realm.DUSKFLATS),
        VOID_SHIP(9, 40, 5, 0, 1, 0, null, Realm.CRYSTALREACH, Realm.DUSKFLATS, Realm.SHARDS);

        final int reach;
        final int slope;
        final int weight;
        private final int[] home;
        private final int[] chest;
        private final List<Realm> realms;

        /**
         * @param reach  how far it goes from the middle
         * @param slope  how far the ground may rise and fall within that
         * @param weight how often it comes up where it can
         * @param chest  where its guarded treasure goes, or null if it has none
         */
        Kind(int reach, int slope, int weight, int homeX, int homeY, int homeZ, int[] chest, Realm... realms) {
            this.reach = reach;
            this.slope = slope;
            this.weight = weight;
            this.home = new int[] {homeX, homeY, homeZ};
            this.chest = chest;
            this.realms = List.of(realms);
        }
    }

    /**
     * One building, or a group of them.
     *
     * @param y    height of its floor's top block
     * @param turn quarter turns clockwise
     */
    public record Site(Kind kind, int x, int y, int z, int turn) {

        /** Where whoever lives here keeps to: somewhere to stand, in the open. */
        public int[] home() {
            return at(kind.home);
        }

        /** Where the treasure they guard is, or null. */
        public int[] chest() {
            return kind.chest == null ? null : at(kind.chest);
        }

        /** True for the few ships with an elytra aboard: there are some 150 ships within 2000 blocks of the End's middle. */
        boolean winged() {
            return kind == Kind.VOID_SHIP && Math.floorMod(Land.hash(77, x, z), WINGED_SHIPS) == 0;
        }

        private int[] at(int[] offset) {
            int dx = turnX(turn, offset[0], offset[2]);
            int dz = turnZ(turn, offset[0], offset[2]);
            return new int[] {x + dx, y + offset[1], z + dz};
        }
    }

    private final long seed;
    private final Ground land;
    private final Map<Long, Optional<Site>> known = new ConcurrentHashMap<>();

    Sites(long seed, Ground land) {
        this.seed = seed;
        this.land = land;
    }

    static int turnX(int turn, int x, int z) {
        return switch (turn & 3) {
            case 0 -> x;
            case 1 -> -z;
            case 2 -> -x;
            default -> z;
        };
    }

    static int turnZ(int turn, int x, int z) {
        return switch (turn & 3) {
            case 0 -> z;
            case 1 -> x;
            case 2 -> -z;
            default -> -x;
        };
    }

    /** What stands in the square this chunk is in. */
    Optional<Site> inSquareOf(int chunkX, int chunkZ) {
        return square(Math.floorDiv(chunkX, SQUARE), Math.floorDiv(chunkZ, SQUARE));
    }

    private Optional<Site> square(int sx, int sz) {
        return known.computeIfAbsent((long) sx << 32 | sz & 0xFFFFFFFFL, k -> find(sx, sz));
    }

    /** Everything within {@code range} blocks. */
    public List<Site> near(int x, int z, int range) {
        List<Site> out = new ArrayList<>();
        int blocks = SQUARE * 16;
        for (int sx = Math.floorDiv(x - range, blocks); sx <= Math.floorDiv(x + range, blocks); sx++) {
            for (int sz = Math.floorDiv(z - range, blocks); sz <= Math.floorDiv(z + range, blocks); sz++) {
                square(sx, sz).filter(s -> Math.hypot(s.x - x, s.z - z) <= range).ifPresent(out::add);
            }
        }
        return out;
    }

    private Optional<Site> find(int sx, int sz) {
        for (int i = 0; i < TRIES; i++) {
            long h = Land.hash(seed + 1009 + i, sx, sz);
            // A chunk's width is left free along the edge, so neighbours never run into each other.
            int x = (sx * SQUARE + 1 + Math.floorMod(h, SQUARE - 2) << 4) + 8;
            int z = (sz * SQUARE + 1 + Math.floorMod(h >>> 12, SQUARE - 2) << 4) + 8;
            Kind kind = pick(land.realmAt(x, z), Math.floorMod(h >>> 24, 10_000) / 10_000.0);
            if (kind != null && Math.hypot(x, z) > land.clearance()) {
                Integer y = floor(kind, x, z);
                if (y != null) {
                    return Optional.of(new Site(kind, x, y, z, (int) (h >>> 50 & 3)));
                }
            }
        }
        return Optional.empty();
    }

    static Kind pick(Realm realm, double roll) {
        int all = 0;
        for (Kind k : Kind.values()) {
            all += k.realms.contains(realm) ? k.weight : 0;
        }
        double left = roll * all;
        for (Kind k : Kind.values()) {
            if (k.realms.contains(realm) && (left -= k.weight) < 0) {
                return k;
            }
        }
        return null;
    }

    /** How high its floor would be, or null if the land won't have it. */
    private Integer floor(Kind kind, int x, int z) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        long sum = 0;
        int n = 0;
        int r = kind.reach;
        for (int dx = -r; dx <= r; dx += Math.max(1, r / 4)) {
            for (int dz = -r; dz <= r; dz += Math.max(1, r / 4)) {
                if (Math.hypot(dx, dz) > r + 2) {
                    continue;
                }
                if (!land.bears(kind, x + dx, z + dz)) {
                    return null;
                }
                int high = land.heightAt(x + dx, z + dz);
                min = Math.min(min, high);
                max = Math.max(max, high);
                sum += high;
                n++;
            }
        }
        if (max - min > kind.slope) {
            return null;
        }
        int y = (int) Math.round(sum / (double) n);
        return kind == Kind.WITCH_HUTS ? Math.max(y, Land.WATER) : y;
    }
}
