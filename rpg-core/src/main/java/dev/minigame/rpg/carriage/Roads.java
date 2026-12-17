package dev.minigame.rpg.carriage;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

/** The real land under a carriage. */
record Roads(World world) implements Ground {

    @Override
    public double height(double x, double z, double fromY) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return Double.NaN;
        }
        int lowest = (int) Math.floor(fromY - STEP_DOWN) - 1;
        for (int y = (int) Math.floor(fromY + STEP_UP); y >= lowest; y--) {
            Block b = world.getBlockAt(bx, y, bz);
            if (unsafe(b.getType())) {
                return Double.NaN;
            }
            double best = Double.NaN;
            if (!Tag.LEAVES.isTagged(b.getType())) {
                for (BoundingBox part : b.getCollisionShape().getBoundingBoxes()) {
                    double top = y + part.getMaxY();
                    if (x - bx >= part.getMinX() && x - bx <= part.getMaxX() && z - bz >= part.getMinZ() && z - bz <= part.getMaxZ()
                            && top <= fromY + STEP_UP && !(top <= best)) {
                        best = top;
                    }
                }
            }
            if (!Double.isNaN(best)) {
                // Horses wade, but don't swim.
                return best < fromY - STEP_DOWN || world.getBlockAt(bx, (int) Math.floor(best + 1.01), bz).isLiquid() ? Double.NaN : best;
            }
        }
        return Double.NaN;
    }

    private static boolean unsafe(Material m) {
        return m == Material.LAVA || m == Material.NETHER_PORTAL || m == Material.END_PORTAL || m == Material.END_GATEWAY
                || m == Material.POWDER_SNOW || Tag.FIRE.isTagged(m) || m == Material.COBWEB;
    }

    @Override
    public boolean clear(double x, double z, double half, double bottom, double top) {
        BoundingBox space = new BoundingBox(x - half, bottom, z - half, x + half, top, z + half);
        for (int bx = (int) Math.floor(x - half); bx < x + half; bx++) {
            for (int bz = (int) Math.floor(z - half); bz < z + half; bz++) {
                if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
                    return false;
                }
                // Fences reach into the block above theirs.
                for (int by = (int) Math.floor(bottom) - 1; by < top; by++) {
                    Block b = world.getBlockAt(bx, by, bz);
                    if (b.isPassable() || Tag.LEAVES.isTagged(b.getType())) {
                        continue;
                    }
                    for (BoundingBox part : b.getCollisionShape().getBoundingBoxes()) {
                        if (part.shift(bx, by, bz).overlaps(space)) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    @Override
    public double pace(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (world.getBlockAt(bx, (int) Math.floor(y + 0.1), bz).isLiquid()) {
            return 0.5;
        }
        Material m = world.getBlockAt(bx, (int) Math.floor(y - 0.1), bz).getType();
        String name = m.name();
        boolean road = m == Material.DIRT_PATH || m == Material.GRAVEL || Tag.PLANKS.isTagged(m) || Tag.SLABS.isTagged(m)
                || Tag.STAIRS.isTagged(m) || name.contains("COBBLE") || name.contains("BRICK") || name.contains("ANDESITE")
                || name.startsWith("SMOOTH_") || name.contains("POLISHED") || name.startsWith("CUT_");
        return road ? 1.3 : m == Material.SOUL_SAND || m == Material.MUD || m == Material.SAND || m == Material.SNOW_BLOCK ? 0.8 : 1;
    }
}
