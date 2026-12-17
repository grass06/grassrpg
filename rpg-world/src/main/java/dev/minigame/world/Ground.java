package dev.minigame.world;

/** What {@link Sites} has to know about a world before anything can be built in it. */
interface Ground {

    Realm realmAt(int x, int z);

    /** The topmost block of solid ground, as far as it's known beforehand. */
    int heightAt(int x, int z);

    /** True if this kind of building can have this column as part of its ground. */
    boolean bears(Sites.Kind kind, int x, int z);

    /** Nothing is built closer to the middle of the world than this. */
    int clearance();
}
