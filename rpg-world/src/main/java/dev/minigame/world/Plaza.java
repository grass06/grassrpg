package dev.minigame.world;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Stairs;

/**
 * The round plaza everyone arrives at: a tall crystal-topped stone in the middle, a ring of lamp posts
 * and benches around it, and an opening on each side for a road.
 */
final class Plaza {

    /** Blocks above the floor the plaza reaches. */
    static final int HEIGHT = 12;

    private Plaza() {
    }

    /** What stands at a spot, {@code dy} blocks above the floor (0 is the floor itself), or null for nothing. */
    static BlockData block(int x, int dy, int z, long noise) {
        double r = Math.hypot(x, z);
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (r > Land.PLAZA_RADIUS + 0.5) {
            return null;
        }
        if (dy == 0) {
            return floor(r, ax, az, noise).createBlockData();
        }
        BlockData heart = monument(x, dy, z, ax, az);
        if (heart != null) {
            return heart;
        }
        if (ax == 11 && az == 5 || ax == 5 && az == 11) { // eight lamp posts, none of them in a road's way
            return switch (dy) {
                case 1 -> Material.CHISELED_STONE_BRICKS.createBlockData();
                case 2, 3 -> Material.STONE_BRICK_WALL.createBlockData();
                case 4 -> Material.LANTERN.createBlockData();
                default -> null;
            };
        }
        if (dy == 1 && (ax == 9 && az >= 6 && az <= 8 || az == 9 && ax >= 6 && ax <= 8)) { // benches facing the stone
            BlockFace back = ax == 9 ? x > 0 ? BlockFace.EAST : BlockFace.WEST : z > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
            return stairs(Material.SPRUCE_STAIRS, back);
        }
        if (dy == 1 && r > Land.PLAZA_RADIUS - 0.6 && ax > 3 && az > 3) { // a low rim, open where the roads come in
            return Material.STONE_BRICK_SLAB.createBlockData();
        }
        return null;
    }

    private static Material floor(double r, int ax, int az, long noise) {
        if (Math.min(ax, az) <= 1 && r > 4.6) {
            return Material.POLISHED_ANDESITE;
        }
        if (r > Land.PLAZA_RADIUS - 1 || r > 7.2 && r < 8.2) {
            return Material.CHISELED_STONE_BRICKS;
        }
        if (r < 4.6) {
            return Material.POLISHED_DEEPSLATE;
        }
        return switch ((int) (noise & 7)) {
            case 0 -> Material.MOSSY_STONE_BRICKS;
            case 1 -> Material.CRACKED_STONE_BRICKS;
            case 2 -> Material.COBBLESTONE;
            default -> Material.STONE_BRICKS;
        };
    }

    private static BlockData monument(int x, int dy, int z, int ax, int az) {
        int wide = Math.max(ax, az);
        if (dy == 1 && wide == 2) {
            return ax == az ? Material.DEEPSLATE_BRICKS.createBlockData() : stairs(Material.DEEPSLATE_BRICK_STAIRS,
                    ax > az ? x > 0 ? BlockFace.WEST : BlockFace.EAST : z > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
        }
        if (dy == 2 && wide == 2 && ax == az) {
            return Material.SOUL_LANTERN.createBlockData();
        }
        if (dy <= 2 && wide <= 1) {
            return Material.POLISHED_DEEPSLATE.createBlockData();
        }
        if (wide == 0) {
            Material m = dy == 5 || dy == 8 ? Material.SEA_LANTERN : dy < 8 ? Material.CHISELED_DEEPSLATE
                    : dy <= 10 ? Material.AMETHYST_BLOCK : dy == 11 ? Material.AMETHYST_CLUSTER : null;
            return m == null ? null : m.createBlockData();
        }
        if (dy <= 6 && ax + az == 1) {
            return (dy == 6 ? Material.DEEPSLATE_BRICK_SLAB : dy == 5 ? Material.DEEPSLATE_BRICK_WALL : Material.DEEPSLATE_BRICKS).createBlockData();
        }
        return null;
    }

    private static BlockData stairs(Material kind, BlockFace facing) {
        Stairs s = (Stairs) kind.createBlockData();
        s.setFacing(facing);
        return s;
    }
}
