package dev.minigame.rpg.carriage;

/** What a carriage needs to know of the land it drives on. */
interface Ground {

    /** The highest a horse can step up, and the furthest it dares to step down. */
    double STEP_UP = 1.1;
    double STEP_DOWN = 1.6;

    /** The height to stand at, coming from {@code fromY}; NaN if it's too steep, too deep or not safe. */
    double height(double x, double z, double fromY);

    /** True if nothing solid is in the way; leaves give way. */
    boolean clear(double x, double z, double half, double bottom, double top);

    /** How well it drives here: 1 for open country, more on a road, less in water. */
    double pace(double x, double y, double z);
}
