package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.SiteSurvey.Cell;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;

import java.util.EnumSet;
import java.util.Set;

/** The world side of {@link SiteSurvey}: tells it what blocks are, and does the digging and filling. */
public final class Site {

    /** Levelled ground around the walls, so the gate never opens onto a bank of earth. */
    public static final int MARGIN = 2;

    private static final Set<Material> GROUND = EnumSet.of(Material.GRAVEL, Material.CLAY, Material.DIRT_PATH,
            Material.SNOW_BLOCK, Material.POWDER_SNOW, Material.PACKED_ICE, Material.BLUE_ICE,
            Material.SANDSTONE, Material.RED_SANDSTONE, Material.CALCITE, Material.DRIPSTONE_BLOCK,
            Material.POINTED_DRIPSTONE, Material.MAGMA_BLOCK, Material.SOUL_SAND, Material.SOUL_SOIL,
            Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM, Material.END_STONE, Material.OBSIDIAN);

    private static final Set<Material> TREE = EnumSet.of(Material.CACTUS, Material.BAMBOO, Material.MANGROVE_ROOTS,
            Material.BROWN_MUSHROOM_BLOCK, Material.RED_MUSHROOM_BLOCK, Material.MUSHROOM_STEM, Material.AZALEA,
            Material.FLOWERING_AZALEA, Material.MOSS_CARPET, Material.PALE_MOSS_CARPET, Material.LILY_PAD, Material.BEE_NEST, Material.PUMPKIN, Material.MELON);

    /** Part of a body of water. Ice is too: what matters is how deep the lake under it is. */
    private static final Set<Material> WATER = EnumSet.of(Material.ICE, Material.FROSTED_ICE, Material.SEAGRASS, Material.TALL_SEAGRASS,
            Material.KELP, Material.KELP_PLANT, Material.BUBBLE_COLUMN);

    private Site() {
    }

    /** Surveys the land for {@code to} at {@code centre}, skipping what {@code from} (if any) already covers. */
    public static SiteSurvey.Result survey(Location centre, Blueprint from, Blueprint to) {
        World world = centre.getWorld();
        return SiteSurvey.surveyRing((x, y, z) -> kind(world.getBlockAt(x, y, z)),
                centre.getBlockX(), centre.getBlockY(), centre.getBlockZ(),
                from == null ? -1 : from.footprintHalfWidth(), from == null ? -1 : from.footprintHalfLength(),
                to.footprintHalfWidth() + MARGIN, to.footprintHalfLength() + MARGIN,
                from == null ? to.totalHeight() : to.wallHeight() + 4);
    }

    /** Levels the site as surveyed. */
    public static void level(Location centre, SiteSurvey.Result survey) {
        World world = centre.getWorld();
        for (Cell c : survey.cut()) {
            world.getBlockAt(c.x(), c.y(), c.z()).setType(Material.AIR, false);
        }
        for (Cell c : survey.fill()) {
            world.getBlockAt(c.x(), c.y(), c.z())
                    .setType(c.y() == centre.getBlockY() - 1 ? Material.GRASS_BLOCK : Material.DIRT, false);
        }
    }

    static Kind kind(Block block) {
        Material type = block.getType();
        if (type.isAir()) {
            return Kind.AIR;
        }
        if (block.isLiquid() || WATER.contains(type)) {
            return Kind.LIQUID;
        }
        if (Tag.CROPS.isTagged(type) || type != Material.BEE_NEST && block.getState(false) instanceof TileState) {
            return Kind.PROTECTED;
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
        return type == Material.SNOW || block.isPassable() ? Kind.PLANT : Kind.BUILT;
    }
}
