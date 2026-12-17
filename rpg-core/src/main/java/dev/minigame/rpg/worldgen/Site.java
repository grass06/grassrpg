package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.SiteSurvey.Cell;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The world side of {@link SiteSurvey}: tells it what blocks are, and does the digging and filling. */
public final class Site {

    /** Levelled ground around the walls, so the gate never opens onto a bank of earth. */
    public static final int MARGIN = 2;

    private static final Set<Material> GROUND = EnumSet.of(Material.GRAVEL, Material.CLAY, Material.DIRT_PATH,
            Material.SNOW_BLOCK, Material.POWDER_SNOW, Material.PACKED_ICE, Material.BLUE_ICE,
            Material.SANDSTONE, Material.RED_SANDSTONE, Material.CALCITE, Material.DRIPSTONE_BLOCK,
            Material.POINTED_DRIPSTONE, Material.MAGMA_BLOCK, Material.SOUL_SAND, Material.SOUL_SOIL,
            Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM, Material.END_STONE, Material.OBSIDIAN);

    private static final Set<Material> TREE = EnumSet.of(Material.CACTUS, Material.COCOA, Material.BAMBOO, Material.MANGROVE_ROOTS,
            Material.BROWN_MUSHROOM_BLOCK, Material.RED_MUSHROOM_BLOCK, Material.MUSHROOM_STEM, Material.AZALEA,
            Material.FLOWERING_AZALEA, Material.MOSS_CARPET, Material.PALE_MOSS_CARPET, Material.LILY_PAD, Material.BEE_NEST, Material.PUMPKIN, Material.MELON);

    /** Part of a body of water. Ice is too: what matters is how deep the lake under it is. */
    private static final Set<Material> WATER = EnumSet.of(Material.ICE, Material.FROSTED_ICE, Material.SEAGRASS, Material.TALL_SEAGRASS,
            Material.KELP, Material.KELP_PLANT, Material.BUBBLE_COLUMN);

    private Site() {
    }

    /** How far above and below the castle a city's streets and buildings may lie. */
    private static final int MAX_SLOPE = 24;

    /** The top of the land somewhere, under any plants and trees. */
    public record Surface(int y, Kind kind) {
    }

    /** Surveys the columns x1..x2, z1..z2 for something {@code height} tall with its floor at {@code floorY}. */
    public static SiteSurvey.Result survey(World world, int x1, int z1, int x2, int z2, int floorY, int height) {
        return SiteSurvey.survey((x, y, z) -> kind(world.getBlockAt(x, y, z)), x1, z1, x2, z2, floorY, height);
    }

    /** The surface at x, z, or null if it lies too far above or below {@code nearY}. */
    public static Surface surface(World world, int x, int z, int nearY) {
        for (int y = nearY + MAX_SLOPE; y >= nearY - MAX_SLOPE; y--) {
            Kind kind = kind(world.getBlockAt(x, y, z));
            if (kind != Kind.AIR && kind != Kind.PLANT && kind != Kind.TREE) {
                return y == nearY + MAX_SLOPE ? null : new Surface(y, kind);
            }
        }
        return null;
    }

    /** Levels a surveyed site whose floor is at {@code floorY}. Deep holes are filled with {@code stone}. */
    public static void level(World world, int floorY, SiteSurvey.Result survey, BlockData stone) {
        Map<Long, Integer> depth = new HashMap<>();
        survey.fill().forEach(c -> depth.merge(column(c), 1, Integer::sum));
        for (Cell c : survey.cut()) {
            Block block = world.getBlockAt(c.x(), c.y(), c.z());
            // Felling a tree tells its neighbours, so whatever is left of the crown decays.
            block.setType(Material.AIR, Tag.LOGS.isTagged(block.getType()) || Tag.LEAVES.isTagged(block.getType()));
            Block below = world.getBlockAt(c.x(), c.y() - 1, c.z());
            if (c.y() == floorY && below.getType() == Material.DIRT) {
                below.setType(Material.GRASS_BLOCK, false);
            }
        }
        for (Cell c : survey.fill()) {
            Block block = world.getBlockAt(c.x(), c.y(), c.z());
            if (depth.get(column(c)) > SiteSurvey.MAX_DIP && c.y() < floorY - 1) {
                block.setBlockData(stone, false);
            } else {
                block.setType(c.y() == floorY - 1 ? Material.GRASS_BLOCK : Material.DIRT, false);
            }
        }
    }

    private static long column(Cell c) {
        return (long) c.x() << 32 | c.z() & 0xFFFFFFFFL;
    }

    /** What's known of a material alone; the rest depends on the block. Cities are planned on several threads. */
    private static final Map<Material, Kind> KNOWN = new ConcurrentHashMap<>();
    /** Whether blocks of a material have more to them than their data, like chests and signs. */
    private static final Map<Material, Boolean> TILE = new ConcurrentHashMap<>();

    /** Found out without looking at the block itself, which only the main thread may do. */
    private static boolean isTile(Material type) {
        return TILE.computeIfAbsent(type, t -> t.createBlockData().createBlockState() instanceof TileState);
    }

    /** What a block is to somebody who wants to build there. */
    public static Kind kindOf(Block block) {
        return kind(block);
    }

    static Kind kind(Block block) {
        Kind known = KNOWN.get(block.getType());
        if (known == null) {
            known = workOut(block);
            if (known == Kind.AIR || known == Kind.LIQUID || known == Kind.TREE || known == Kind.GROUND) {
                KNOWN.put(block.getType(), known);
            }
        }
        return known;
    }

    private static Kind workOut(Block block) {
        Material type = block.getType();
        if (type.isAir()) {
            return Kind.AIR;
        }
        if (block.isLiquid() || WATER.contains(type)) {
            return Kind.LIQUID;
        }
        if (Tag.LEAVES.isTagged(type) || TREE.contains(type)
                || Tag.LOGS.isTagged(type) && !type.name().startsWith("STRIPPED_")) {
            return Kind.TREE;
        }
        if (GROUND.contains(type) || Tag.DIRT.isTagged(type) || Tag.SUBSTRATE_OVERWORLD.isTagged(type) || Tag.SAND.isTagged(type)
                || Tag.TERRACOTTA.isTagged(type) || Tag.BASE_STONE_OVERWORLD.isTagged(type)
                || Tag.BASE_STONE_NETHER.isTagged(type) || type.name().endsWith("_ORE")) {
            return Kind.GROUND;
        }
        if (Tag.CROPS.isTagged(type) || isTile(type)) {
            return Kind.PROTECTED;
        }
        return type == Material.SNOW || block.isPassable() ? Kind.PLANT : Kind.BUILT;
    }
}
