package dev.minigame.rpg.monster;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Finding room to stand. */
final class Places {

    private Places() {
    }

    /** The nearest height at which someone could stand here, or null if there's none within 8 blocks. */
    static Location standing(Location near) {
        World w = near.getWorld();
        int x = near.getBlockX();
        int z = near.getBlockZ();
        if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        for (int i = 0; i <= 16; i++) {
            int y = near.getBlockY() + ((i & 1) == 0 ? i / 2 : -(i + 1) / 2);
            Block floor = w.getBlockAt(x, y - 1, z);
            if (floor.isSolid() && free(w, x, y, z) && free(w, x, y + 1, z)) {
                return new Location(w, x + 0.5, y, z + 0.5);
            }
        }
        return null;
    }

    private static boolean free(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        return b.isPassable() && !b.isLiquid();
    }
}
