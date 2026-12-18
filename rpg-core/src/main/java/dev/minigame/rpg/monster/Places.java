package dev.minigame.rpg.monster;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finding room to stand. */
public final class Places {

    private Places() {
    }

    /** The nearest height at which someone could stand here, or null if there's none within 8 blocks. */
    public static Location standing(Location near) {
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

    /** Everywhere within {@code range} blocks that can be walked to from here, starting with here; empty if nobody can stand here. */
    static List<Location> around(Location from, int range) {
        World w = from.getWorld();
        List<Location> out = new ArrayList<>();
        Set<Location> seen = new HashSet<>();
        ArrayDeque<Location> next = new ArrayDeque<>();
        Location start = new Location(w, from.getBlockX(), from.getBlockY(), from.getBlockZ());
        if (stands(start)) {
            next.add(start);
            seen.add(start);
        }
        while (!next.isEmpty()) {
            Location at = next.poll();
            out.add(at.clone().add(0.5, 0, 0.5));
            for (int i = 0; i < 4; i++) {
                for (int dy = 1; dy >= -1; dy--) {
                    Location to = at.clone().add(i == 0 ? 1 : i == 1 ? -1 : 0, dy, i == 2 ? 1 : i == 3 ? -1 : 0);
                    if (Math.hypot(to.getX() - start.getX(), to.getZ() - start.getZ()) <= range && stands(to) && seen.add(to)) {
                        next.add(to);
                    }
                }
            }
        }
        return out;
    }

    private static boolean stands(Location at) {
        World w = at.getWorld();
        int x = at.getBlockX();
        int y = at.getBlockY();
        int z = at.getBlockZ();
        return w.isChunkLoaded(x >> 4, z >> 4) && w.getBlockAt(x, y - 1, z).isSolid() && free(w, x, y, z) && free(w, x, y + 1, z);
    }

    private static boolean free(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        return b.isPassable() && !b.isLiquid();
    }
}
