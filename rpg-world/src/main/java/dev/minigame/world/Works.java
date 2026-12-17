package dev.minigame.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.Gate;
import org.bukkit.block.data.type.Wall;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.EntityType;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTables;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A building site: lets a building be put up as if it always stood at 0, 0 with its front towards +z,
 * and turns it into place. What to build with is given as text: a block as commands know it, or several
 * to mix, such as {@code "stone_bricks*4|cracked_stone_bricks"}.
 */
final class Works {

    private static final StructureRotation[] TURNS = {StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
            StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90};
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final Map<String, BlockData[]> MIXES = new ConcurrentHashMap<>();

    private record Joint(int x, int y, int z) {
    }

    final Random rng;
    private final LimitedRegion region;
    private final Sites.Site site;
    /** Fences and the like, which have to be joined to what's next to them. */
    private final List<Joint> joints = new ArrayList<>();

    Works(LimitedRegion region, Sites.Site site, Random rng) {
        this.region = region;
        this.site = site;
        this.rng = rng;
    }

    private static BlockData[] mix(String text) {
        return MIXES.computeIfAbsent(text, t -> {
            List<BlockData> all = new ArrayList<>();
            for (String part : t.split("\\|")) {
                String[] p = part.split("\\*");
                BlockData b = Bukkit.createBlockData("minecraft:" + p[0]);
                for (int i = p.length < 2 ? 1 : Integer.parseInt(p[1]); i > 0; i--) {
                    all.add(b);
                }
            }
            return all.toArray(BlockData[]::new);
        });
    }

    private int wx(int x, int z) {
        return site.x() + Sites.turnX(site.turn(), x, z);
    }

    private int wz(int x, int z) {
        return site.z() + Sites.turnZ(site.turn(), x, z);
    }

    void put(int x, int y, int z, String what) {
        int wx = wx(x, z);
        int wy = site.y() + y;
        int wz = wz(x, z);
        if (!region.isInRegion(wx, wy, wz)) {
            return;
        }
        BlockData[] mix = mix(what);
        BlockData b = mix[mix.length == 1 ? 0 : rng.nextInt(mix.length)];
        if (site.turn() != 0) {
            b = b.clone();
            b.rotate(TURNS[site.turn()]);
        }
        region.setBlockData(wx, wy, wz, b);
        if (b instanceof MultipleFacing || b instanceof Wall) {
            joints.add(new Joint(wx, wy, wz));
        }
    }

    Material type(int x, int y, int z) {
        int wx = wx(x, z);
        int wz = wz(x, z);
        return region.isInRegion(wx, site.y() + y, wz) ? region.getType(wx, site.y() + y, wz) : Material.STONE;
    }

    /** Puts something only where there's nothing, or only a plant. */
    void fill(int x, int y, int z, String what) {
        Material now = type(x, y, z);
        if (now.isAir() || Tag.REPLACEABLE.isTagged(now)) {
            put(x, y, z, what);
        }
    }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, String what) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    put(x, y, z, what);
                }
            }
        }
    }

    void air(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    if (!type(x, y, z).isAir()) {
                        put(x, y, z, "air");
                    }
                }
            }
        }
    }

    /** Four walls without floor or roof. */
    void walls(int x1, int y1, int z1, int x2, int y2, int z2, String what) {
        box(x1, y1, z1, x2, y2, z1, what);
        box(x1, y1, z2, x2, y2, z2, what);
        box(x1, y1, z1 + 1, x1, y2, z2 - 1, what);
        box(x2, y1, z1 + 1, x2, y2, z2 - 1, what);
    }

    void disc(double cx, int y, double cz, double r, String what) {
        ring(cx, y, cz, -1, r, what);
    }

    /** Everything further than {@code inner} and no further than {@code outer} from the middle. */
    void ring(double cx, int y, double cz, double inner, double outer, String what) {
        for (int x = (int) Math.floor(cx - outer); x <= cx + outer; x++) {
            for (int z = (int) Math.floor(cz - outer); z <= cz + outer; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > inner && d <= outer) {
                    put(x, y, z, what);
                }
            }
        }
    }

    /** Levels a rectangle: a floor, something under it down to the ground, and free air above. */
    void pad(int x1, int z1, int x2, int z2, int high, String floor, String footing) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                level(x, z, high, floor, footing);
            }
        }
    }

    void roundPad(double r, int high, String floor, String footing) {
        for (int x = (int) -r; x <= r; x++) {
            for (int z = (int) -r; z <= r; z++) {
                if (Math.hypot(x, z) <= r) {
                    level(x, z, high, floor, footing);
                }
            }
        }
    }

    private void level(int x, int z, int high, String floor, String footing) {
        air(x, 1, z, x, high, z);
        put(x, 0, z, floor);
        foot(x, -1, z, footing);
    }

    /** Goes down from here until it meets solid ground. */
    void foot(int x, int y, int z, String what) {
        for (int i = 0; i < 14 && !ground(type(x, y, z)); i++, y--) {
            put(x, y, z, what);
        }
    }

    private static boolean ground(Material m) {
        return m.isOccluding() && !Tag.LOGS.isTagged(m) && !Tag.LEAVES.isTagged(m);
    }

    /**
     * Makes sure the front can be walked up to: from the floor at {@code z} outwards the ground is dug away
     * or filled up until it meets the land, a step at a time.
     */
    void approach(int half, int z, String floor) {
        for (int y = 0; z <= 22; z++) {
            y += Integer.signum(ground(0, z, 12) - y);
            for (int x = -half; x <= half; x++) {
                int now = ground(x, z, 12);
                if (now != y || !type(x, y + 1, z).isAir()) {
                    air(x, y + 1, z, x, y + 5, z);
                    put(x, y, z, floor);
                    foot(x, y - 1, z, floor);
                }
            }
        }
    }

    /** The ground's top block at x, z, between {@code span} above and below the floor. */
    int ground(int x, int z, int span) {
        for (int y = span; y > -span; y--) {
            if (ground(type(x, y, z))) {
                return y;
            }
        }
        return -span;
    }

    /** A chest with something in it. */
    void loot(int x, int y, int z, String facing, LootTables what) {
        put(x, y, z, "chest[facing=" + facing + "]");
        if (state(x, y, z) instanceof Chest chest) {
            chest.setLootTable(what.getLootTable());
            chest.setSeed(rng.nextLong());
            region.setBlockState(wx(x, z), site.y() + y, wz(x, z), chest);
        }
    }

    /** The chest whoever lives here guards. It's empty: their defeat fills it. */
    void treasure(String facing) {
        int[] at = site.chest();
        BlockData b = mix("chest[facing=" + facing + "]")[0].clone();
        b.rotate(TURNS[site.turn()]);
        if (region.isInRegion(at[0], at[1], at[2])) {
            region.setBlockData(at[0], at[1], at[2], b);
        }
    }

    /** A chest with just this in it. */
    void gift(int x, int y, int z, String facing, Material what) {
        put(x, y, z, "chest[facing=" + facing + "]");
        if (state(x, y, z) instanceof Chest chest) {
            chest.getSnapshotInventory().setItem(13, new ItemStack(what));
            region.setBlockState(wx(x, z), site.y() + y, wz(x, z), chest);
        }
    }

    void spawner(int x, int y, int z, EntityType what) {
        put(x, y, z, "spawner");
        if (state(x, y, z) instanceof CreatureSpawner s) {
            s.setSpawnedType(what);
            region.setBlockState(wx(x, z), site.y() + y, wz(x, z), s);
        }
    }

    /** Someone who has always lived here, and isn't going to leave. */
    void creature(int x, int y, int z, EntityType what) {
        int wx = wx(x, z);
        int wz = wz(x, z);
        if (region.isInRegion(wx, site.y() + y, wz)) {
            region.spawnEntity(new Location(null, wx + 0.5, site.y() + y, wz + 0.5), what);
        }
    }

    private BlockState state(int x, int y, int z) {
        int wx = wx(x, z);
        int wz = wz(x, z);
        return region.isInRegion(wx, site.y() + y, wz) ? region.getBlockState(wx, site.y() + y, wz) : null;
    }

    /** Joins fences, walls and bars to their neighbours; done once everything stands. */
    void finish() {
        for (Joint j : joints) {
            BlockData b = region.getBlockData(j.x, j.y, j.z);
            boolean open = region.getType(j.x, j.y + 1, j.z).isAir();
            int joined = 0;
            boolean[] side = new boolean[4];
            for (int i = 0; i < 4; i++) {
                int nx = j.x + SIDES[i].getModX();
                int nz = j.z + SIDES[i].getModZ();
                side[i] = region.isInRegion(nx, j.y, nz) && joins(b, region.getBlockData(nx, j.y, nz));
                joined += side[i] ? 1 : 0;
            }
            if (b instanceof Wall w) {
                for (int i = 0; i < 4; i++) {
                    w.setHeight(SIDES[i], side[i] ? open ? Wall.Height.LOW : Wall.Height.TALL : Wall.Height.NONE);
                }
                w.setUp(!open || joined != 2 || side[0] != side[2]);
                region.setBlockData(j.x, j.y, j.z, w);
            } else if (b instanceof MultipleFacing m && m.getAllowedFaces().contains(BlockFace.NORTH)) {
                for (int i = 0; i < 4; i++) {
                    m.setFace(SIDES[i], side[i]);
                }
                region.setBlockData(j.x, j.y, j.z, m);
            }
        }
    }

    private static boolean joins(BlockData a, BlockData b) {
        Material m = b.getMaterial();
        if (m.isOccluding() && !Tag.LEAVES.isTagged(m)) {
            return true;
        }
        if (a instanceof Fence) {
            return b instanceof Fence || b instanceof Gate;
        }
        boolean thin = b instanceof Wall || b instanceof MultipleFacing && !(b instanceof Fence) && !m.name().contains("VINE") && !m.name().equals("FIRE");
        return thin || a instanceof Wall && b instanceof Gate;
    }
}
