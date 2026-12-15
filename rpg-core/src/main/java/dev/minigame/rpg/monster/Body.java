package dev.minigame.rpg.monster;

import org.bukkit.entity.Mob;

/** What players see of a monster whose mind is an invisible mob. */
interface Body {

    /** Follows the mob; runs every tick. */
    void tick(Mob mob);

    /** Shows a blow being struck. */
    void attack();

    /** Shows a blow being taken. */
    void hurt();

    /** Falls down, and is gone shortly after. */
    void die();

    /** Vanishes at once. */
    void remove();
}
