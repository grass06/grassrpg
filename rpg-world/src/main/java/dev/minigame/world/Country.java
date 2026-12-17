package dev.minigame.world;

import org.bukkit.World;

import java.util.List;
import java.util.Optional;

/** What other plugins can ask about the world; found through the server's services manager. */
public interface Country {

    /**
     * A building, or a group of them, whether or not its chunks have been made yet.
     *
     * @param kind  which of {@link Sites.Kind}, by name
     * @param at    x, y, z of its middle, at the floor
     * @param home  x, y, z where whoever lives there would stand
     * @param chest x, y, z of the treasure they guard, or null if it has none
     */
    record Place(String kind, int[] at, int[] home, int[] chest) {
    }

    /** The {@link Realm} here by name, or empty in a world that isn't ours. */
    Optional<String> realm(World world, int x, int z);

    /** Every building whose middle is within {@code range} blocks. */
    List<Place> places(World world, int x, int z, int range);
}
