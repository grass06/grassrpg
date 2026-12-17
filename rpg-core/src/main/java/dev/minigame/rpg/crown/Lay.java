package dev.minigame.rpg.crown;

/** The lie of the land as it was made, known without loading any of it. Safe to ask from any thread. */
public interface Lay {

    /** What {@link #height} says where nothing can stand: lava and craters. */
    int NOWHERE = Integer.MIN_VALUE;
    /** Water stands up to and including this height. */
    int WATER = 62;

    /** The topmost block of solid ground, below {@link #WATER} for the beds of rivers and seas. */
    int height(int x, int z);

    /** True if something the world came with stands within {@code range} blocks. */
    boolean built(int x, int z, int range);
}
