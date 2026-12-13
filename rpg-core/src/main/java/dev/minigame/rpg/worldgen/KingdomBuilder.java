package dev.minigame.rpg.worldgen;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Places a {@link Blueprint} into the world as real blocks: a walled courtyard with corner towers
 * and a gate, and a central keep. Runtime only (needs a {@link World}); the shape it builds is
 * decided by the pure {@link KingdomGenerator}, so this class just lays bricks. Sizes are modest, so
 * a build is a one-shot command, not a per-tick job.
 */
public final class KingdomBuilder {

    private KingdomBuilder() {
    }

    /** Build the blueprint centred on {@code centre}. Returns the number of blocks placed. */
    public static int build(World world, Location centre, Blueprint bp) {
        Material wall = mat(bp.palette().wall(), Material.STONE_BRICKS);
        Material floor = mat(bp.palette().floor(), Material.STONE);
        Material roof = mat(bp.palette().roof(), Material.DARK_OAK_PLANKS);
        Material accent = mat(bp.palette().accent(), Material.GOLD_BLOCK);

        int cx = centre.getBlockX();
        int cz = centre.getBlockZ();
        int groundY = centre.getBlockY();
        int placed = 0;

        // courtyard floor
        for (int x = -bp.halfWidth(); x <= bp.halfWidth(); x++) {
            for (int z = -bp.halfLength(); z <= bp.halfLength(); z++) {
                placed += set(world, cx + x, groundY - 1, cz + z, floor);
            }
        }

        // perimeter wall with a gate gap
        for (int x = -bp.halfWidth(); x <= bp.halfWidth(); x++) {
            placed += wallColumn(world, cx + x, groundY, cz - bp.halfLength(), bp.wallHeight(), wall,
                    bp.gate() == GateSide.NORTH && Math.abs(x) <= 1);
            placed += wallColumn(world, cx + x, groundY, cz + bp.halfLength(), bp.wallHeight(), wall,
                    bp.gate() == GateSide.SOUTH && Math.abs(x) <= 1);
        }
        for (int z = -bp.halfLength(); z <= bp.halfLength(); z++) {
            placed += wallColumn(world, cx - bp.halfWidth(), groundY, cz + z, bp.wallHeight(), wall,
                    bp.gate() == GateSide.WEST && Math.abs(z) <= 1);
            placed += wallColumn(world, cx + bp.halfWidth(), groundY, cz + z, bp.wallHeight(), wall,
                    bp.gate() == GateSide.EAST && Math.abs(z) <= 1);
        }

        // corner towers
        int th = bp.wallHeight() + 3;
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                int tx = cx + sx * bp.halfWidth();
                int tz = cz + sz * bp.halfLength();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int y = 0; y < th; y++) {
                            placed += set(world, tx + dx, groundY + y, tz + dz, wall);
                        }
                    }
                }
                placed += set(world, tx, groundY + th, tz, accent); // a beacon-like cap
            }
        }

        // central keep: hollow box with a roof cap and a doorway
        Blueprint.Keep k = bp.keep();
        for (int x = -k.halfWidth(); x <= k.halfWidth(); x++) {
            for (int z = -k.halfLength(); z <= k.halfLength(); z++) {
                boolean edge = Math.abs(x) == k.halfWidth() || Math.abs(z) == k.halfLength();
                for (int y = 0; y < k.height(); y++) {
                    boolean doorway = z == -k.halfLength() && Math.abs(x) <= 0 && y <= 1;
                    if (edge && !doorway) {
                        placed += set(world, cx + x, groundY + y, cz + z, wall);
                    }
                }
                placed += set(world, cx + x, groundY + k.height(), cz + z, roof); // roof cap
            }
        }
        placed += set(world, cx, groundY + k.height() + 1, cz, accent); // crown the keep

        return placed;
    }

    private static int wallColumn(World world, int x, int groundY, int z, int height, Material wall, boolean gate) {
        int placed = 0;
        for (int y = 0; y < height; y++) {
            if (gate && y <= 2) {
                continue; // leave the gateway open
            }
            placed += set(world, x, groundY + y, z, wall);
        }
        return placed;
    }

    private static int set(World world, int x, int y, int z, Material material) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(material, false);
        return 1;
    }

    private static Material mat(String name, Material fallback) {
        Material m = Material.matchMaterial(name);
        return m != null ? m : fallback;
    }
}
