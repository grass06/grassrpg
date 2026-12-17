package dev.minigame.world;

import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

/** A world of {@link Realm}s with nothing in it built by the game itself: that's all from {@link Sites}. */
abstract class RealmGenerator extends ChunkGenerator {

    abstract Realm realm(WorldInfo world, int x, int z);

    /** Tells stretches of the same realm apart, for giving them names. */
    abstract int place(WorldInfo world, int x, int z);

    abstract Sites sites(WorldInfo world);

    /** A value at block x, z of a chunk, from a grid with one every four blocks. */
    static double between(double[] grid, int x, int z) {
        int g = (x >> 2) * 5 + (z >> 2);
        double fx = (x & 3) / 4.0;
        double fz = (z & 3) / 4.0;
        return (grid[g] * (1 - fz) + grid[g + 1] * fz) * (1 - fx) + (grid[g + 5] * (1 - fz) + grid[g + 6] * fz) * fx;
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return true;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return true;
    }

    /** No villages, temples, fortresses or cities. */
    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }
}
