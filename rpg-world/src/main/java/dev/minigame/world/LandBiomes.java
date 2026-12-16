package dev.minigame.world;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tells the server which biome is where, so trees, flowers, animals and weather match the land. */
final class LandBiomes extends BiomeProvider {

    /** Caves this far under the surface have a country of their own. */
    private static final int DEPTH = 24;

    private final Land land;
    private final Map<String, Biome> byKey = new HashMap<>();

    LandBiomes(Land land) {
        this.land = land;
        for (String key : Land.biomes()) {
            byKey.put(key, Registry.BIOME.getOrThrow(NamespacedKey.minecraft(key)));
        }
    }

    @Override
    public Biome getBiome(WorldInfo world, int x, int y, int z) {
        Land.Column c = land.column(x, z);
        if (y < c.height() - DEPTH && !c.crater()) {
            switch (c.below()) {
                case LUSH -> {
                    return byKey.get("lush_caves");
                }
                case DRIPSTONE -> {
                    return byKey.get("dripstone_caves");
                }
                case DEEP_DARK -> {
                    if (y < -12) {
                        return byKey.get("deep_dark");
                    }
                }
                case PLAIN -> {
                }
            }
        }
        return byKey.get(c.biome());
    }

    @Override
    public List<Biome> getBiomes(WorldInfo world) {
        return List.copyOf(byKey.values());
    }
}
