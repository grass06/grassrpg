package dev.minigame.world;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.loot.LootTables;

import java.util.Random;

/** What to find on the way: the buildings of {@link Sites}, the giant trees of the Elderwood, and small ruins. */
final class Landmarks extends SitePopulator {

    /** There's at most one ruin in each square of this many chunks. */
    private static final int RUIN_SQUARE = 18;

    private final Land land;
    private final Sites sites;

    Landmarks(Land land, Sites sites) {
        super(sites);
        this.land = land;
        this.sites = sites;
    }

    @Override
    public void populate(WorldInfo world, Random random, int chunkX, int chunkZ, LimitedRegion region) {
        fillDungeons(region);
        super.populate(world, random, chunkX, chunkZ, region);
        Sites.Site site = sites.inSquareOf(chunkX, chunkZ).orElse(null);
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        Land.Column c = land.column(x, z);
        if (c.wet() || c.isle() || c.realm() == Realm.HEARTLANDS || Math.abs(land.road(x, z)) < 12) {
            return;
        }
        if (site != null && Math.hypot(site.x() - x, site.z() - z) < site.kind().reach + 16) {
            return;
        }
        Random rng = new Random(Land.hash(world.getSeed() + 11, chunkX, chunkZ));
        if (c.realm() == Realm.ELDERWOOD && rng.nextInt(6) == 0) {
            giant(region, x, c.height(), z, rng);
        } else if (ruinHere(world.getSeed(), chunkX, chunkZ) && level(x, z)) {
            ruin(region, x, c.height(), z, c.realm(), rng);
        }
    }

    /** The game's own little dungeons count as decoration, so they come anyway; what makes one goes. */
    private static void fillDungeons(LimitedRegion region) {
        for (BlockState s : region.getTileEntities()) {
            if (!(s instanceof CreatureSpawner)) {
                continue;
            }
            for (int x = s.getX() - 5; x <= s.getX() + 5; x++) {
                for (int z = s.getZ() - 5; z <= s.getZ() + 5; z++) {
                    for (int y = s.getY() - 1; y <= s.getY() + 5; y++) {
                        if (!region.isInRegion(x, y, z)) {
                            continue;
                        }
                        Material m = region.getType(x, y, z);
                        if (m == Material.SPAWNER || m == Material.CHEST) {
                            region.setType(x, y, z, Material.CAVE_AIR);
                        } else if (m == Material.COBBLESTONE || m == Material.MOSSY_COBBLESTONE) {
                            region.setType(x, y, z, y < 0 ? Material.DEEPSLATE : Material.STONE);
                        }
                    }
                }
            }
        }
    }

    static boolean ruinHere(long seed, int chunkX, int chunkZ) {
        long h = Land.hash(seed + 13, Math.floorDiv(chunkX, RUIN_SQUARE), Math.floorDiv(chunkZ, RUIN_SQUARE));
        return Math.floorMod(chunkX, RUIN_SQUARE) == Math.floorMod(h, RUIN_SQUARE)
                && Math.floorMod(chunkZ, RUIN_SQUARE) == Math.floorMod(h >>> 20, RUIN_SQUARE);
    }

    private boolean level(int x, int z) {
        int y = land.heightAt(x, z);
        for (int dx = -5; dx <= 5; dx += 5) {
            for (int dz = -5; dz <= 5; dz += 5) {
                if (Math.abs(land.heightAt(x + dx, z + dz) - y) > 2 || land.column(x + dx, z + dz).wet()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void put(LimitedRegion region, int x, int y, int z, BlockData what) {
        if (region.isInRegion(x, y, z)) {
            region.setBlockData(x, y, z, what);
        }
    }

    /** Puts something where there's nothing but air or plants. */
    private static void fill(LimitedRegion region, int x, int y, int z, BlockData what) {
        if (region.isInRegion(x, y, z)) {
            Material now = region.getType(x, y, z);
            if (now.isAir() || Tag.REPLACEABLE.isTagged(now)) {
                region.setBlockData(x, y, z, what);
            }
        }
    }

    /** A trunk four or five blocks thick, with roots, and a crown of several great tufts of leaves. */
    private static void giant(LimitedRegion region, int x, int ground, int z, Random rng) {
        BlockData wood = Material.DARK_OAK_WOOD.createBlockData();
        Leaves leaves = (Leaves) Material.DARK_OAK_LEAVES.createBlockData();
        leaves.setPersistent(true);
        int height = 27 + rng.nextInt(12);
        for (int dy = -3; dy <= height; dy++) {
            double r = 2.3 - 1.1 * dy / height + (dy < 4 ? (4 - dy) * 0.35 : 0);
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz <= r * r) {
                        put(region, x + dx, ground + dy, z + dz, wood);
                    }
                }
            }
        }
        tuft(region, x, ground + height + 1, z, 6, leaves, rng);
        int branches = 6 + rng.nextInt(3);
        for (int i = 0; i < branches; i++) {
            double turn = (i + rng.nextDouble() * 0.6) * 2 * Math.PI / branches;
            int from = ground + height * (45 + rng.nextInt(45)) / 100;
            double length = 6 + rng.nextInt(5);
            for (double t = 1; t <= length; t += 0.5) {
                put(region, (int) Math.round(x + Math.cos(turn) * t), (int) Math.round(from + t * 0.55),
                        (int) Math.round(z + Math.sin(turn) * t), wood);
            }
            tuft(region, (int) Math.round(x + Math.cos(turn) * length), (int) Math.round(from + length * 0.55) + 1,
                    (int) Math.round(z + Math.sin(turn) * length), 4 + rng.nextInt(2), leaves, rng);
        }
    }

    private static void tuft(LimitedRegion region, int x, int y, int z, int r, BlockData leaves, Random rng) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= r / 2 + 1; dy++) {
                    double d = (dx * dx + dz * dz) / (double) (r * r) + dy * dy / (dy < 0 ? 5.0 : r * r * 0.4);
                    if (d <= 0.8 || d <= 1.05 && rng.nextInt(3) > 0) {
                        fill(region, x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    private static Material[] masonry(Realm realm) {
        return switch (realm) {
            case DUNES -> new Material[] {Material.CUT_SANDSTONE, Material.SMOOTH_SANDSTONE, Material.CHISELED_SANDSTONE};
            case REDROCK -> new Material[] {Material.CUT_RED_SANDSTONE, Material.SMOOTH_RED_SANDSTONE, Material.CHISELED_RED_SANDSTONE};
            case ASHLANDS -> new Material[] {Material.POLISHED_BLACKSTONE_BRICKS, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS,
                    Material.CHISELED_POLISHED_BLACKSTONE};
            case FROSTSPIRE, FROSTPINE -> new Material[] {Material.STONE_BRICKS, Material.PACKED_ICE, Material.CHISELED_STONE_BRICKS};
            default -> new Material[] {Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS, Material.CHISELED_STONE_BRICKS};
        };
    }

    private static BlockData pick(Material[] stone, Random rng) {
        int roll = rng.nextInt(10);
        return stone[roll < 5 ? 0 : roll < 9 ? 1 : 2].createBlockData();
    }

    private static void ruin(LimitedRegion region, int x, int ground, int z, Realm realm, Random rng) {
        Material[] stone = masonry(realm);
        boolean tower = rng.nextBoolean();
        double lean = rng.nextDouble() * 2 * Math.PI;
        int r = 4;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > r + 0.3) {
                    continue;
                }
                for (int dy = -3; dy <= 0; dy++) { // a footing, so nothing hangs over a dip
                    if (dy < 0 || rng.nextInt(5) > 0) {
                        put(region, x + dx, ground + dy, z + dz, pick(stone, rng));
                    }
                }
                int high = 0;
                if (tower) { // a round wall, broken off at a slant, with a way in on the south side
                    if (d > r - 0.7 && !(dz > 0 && Math.abs(dx) <= 1)) {
                        high = (int) (5 + 4 * Math.sin(Math.atan2(dz, dx) + lean)) + rng.nextInt(2);
                    }
                } else if (Math.abs(dx) == 3 && Math.abs(dz) == 3 || d == r) { // a ring of pillars, few of them whole
                    high = 1 + rng.nextInt(6);
                }
                for (int dy = 1; dy <= Math.max(high, 4); dy++) {
                    put(region, x + dx, ground + dy, z + dz, dy <= high ? pick(stone, rng) : Material.AIR.createBlockData());
                }
            }
        }
        for (int i = 0; i < 6; i++) { // rubble
            int bx = x + rng.nextInt(15) - 7;
            int bz = z + rng.nextInt(15) - 7;
            int y = region.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (Math.abs(y - ground) <= 2) {
                fill(region, bx, y + 1, bz, pick(stone, rng));
            }
        }
        region.setType(x, ground, z, stone[2]);
        region.setType(x, ground + 1, z, Material.CHEST);
        if (region.getBlockState(x, ground + 1, z) instanceof Chest chest) {
            LootTables loot = switch (realm) {
                case DUNES, REDROCK -> LootTables.DESERT_PYRAMID;
                case JUNGLE -> LootTables.JUNGLE_TEMPLE;
                case ASHLANDS -> LootTables.RUINED_PORTAL;
                default -> LootTables.SIMPLE_DUNGEON;
            };
            chest.setLootTable(loot.getLootTable());
            chest.setSeed(rng.nextLong());
            region.setBlockState(x, ground + 1, z, chest);
        }
    }
}
