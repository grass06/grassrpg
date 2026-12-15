package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CastlePlan.Part;
import dev.minigame.rpg.worldgen.CastlePlan.Pos;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.Map;

/**
 * Lays the blocks of a {@link CastlePlan} into the world. Runtime only; what goes where is decided by
 * the pure plan. Sizes are modest, so building is a one-shot command, not a per-tick job.
 */
public final class KingdomBuilder {

    private KingdomBuilder() {
    }

    /** Builds a whole castle centred on {@code centre} (floor level). Returns the blocks placed. */
    public static int build(Location centre, Blueprint bp) {
        Map<Pos, Part> plan = CastlePlan.of(bp);
        plan.forEach((pos, part) -> at(centre, pos).setType(material(bp.palette(), part), false));
        return plan.size();
    }

    /**
     * Grows the castle at {@code centre} from one size to the next. Players may have changed things
     * since, so old walls only come down where the castle's own material still stands, and new walls
     * only go up where there is room. Returns the blocks placed.
     */
    public static int expand(Location centre, Blueprint from, Blueprint to) {
        CastlePlan.Expansion expansion = CastlePlan.expansion(from, to);
        expansion.remove().forEach((pos, part) -> {
            Block b = at(centre, pos);
            if (b.getType() == material(from.palette(), part)) {
                b.setType(Material.AIR); // with physics, so torches on the old wall drop instead of floating
            }
        });
        int placed = 0;
        for (Map.Entry<Pos, Part> e : expansion.place().entrySet()) {
            Block b = at(centre, e.getKey());
            if (e.getValue() == Part.FLOOR || b.isPassable() && !b.isLiquid()) {
                b.setType(material(to.palette(), e.getValue()), false);
                placed++;
            }
        }
        return placed;
    }

    private static Block at(Location centre, Pos pos) {
        return centre.getWorld().getBlockAt(centre.getBlockX() + pos.x(), centre.getBlockY() + pos.y(),
                centre.getBlockZ() + pos.z());
    }

    private static Material material(Palette palette, Part part) {
        return switch (part) {
            case WALL -> mat(palette.wall(), Material.STONE_BRICKS);
            case FLOOR -> mat(palette.floor(), Material.STONE);
            case ROOF -> mat(palette.roof(), Material.DARK_OAK_PLANKS);
            case ACCENT -> mat(palette.accent(), Material.GOLD_BLOCK);
        };
    }

    private static Material mat(String name, Material fallback) {
        Material m = Material.matchMaterial(name);
        return m != null ? m : fallback;
    }
}
