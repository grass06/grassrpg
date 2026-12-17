package dev.minigame.rpg.monster;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.crown.Lay;
import org.bukkit.World;

import java.util.List;

/** What the land is like, as far as the monsters care. */
public interface Regions {

    /**
     * A building somebody lives in.
     *
     * @param at    x, y, z of its middle
     * @param home  x, y, z where they would stand
     * @param chest x, y, z of what they guard
     */
    record Abode(LairKind kind, int[] at, int[] home, int[] chest) {
    }

    /** The realm here by name, or "" if the world has none. */
    String realm(World world, int x, int z);

    /** Every such building within {@code range} blocks. */
    List<Abode> abodes(World world, int x, int z, int range);

    /** True if anything at all stands within {@code range} blocks, lived in or not. */
    boolean built(World world, int x, int z, int range);

    /** The lie of the land in a world of ours, or null in any other. */
    default Lay lay(World world) {
        return null;
    }

    Regions NONE = new Regions() {
        @Override
        public String realm(World world, int x, int z) {
            return "";
        }

        @Override
        public List<Abode> abodes(World world, int x, int z, int range) {
            return List.of();
        }

        @Override
        public boolean built(World world, int x, int z, int range) {
            return false;
        }
    };
}
