package dev.minigame.rpg.monster;

import org.bukkit.Location;

/** How dangerous the world is, and where it's safe. */
public interface Wilds {

    /** The level of monsters here. */
    int level(Location at);

    /** True inside a city, where no monsters appear of their own accord. */
    boolean inCity(Location at);

    /** True where a lair may stand: well away from cities, claimed land and the world's spawn. */
    boolean wilderness(Location at);
}
