package dev.minigame.world;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/** Turns {@link Depths} into blocks. Ores, fungi, glowstone and fires are left to the game. */
final class NetherGenerator extends RealmGenerator {

    private record Made(Depths land, Sites sites, Noise rough, Noise patches) {
    }

    private final Map<Long, Made> made = new ConcurrentHashMap<>();

    private Made of(WorldInfo world) {
        return made.computeIfAbsent(world.getSeed(), s -> {
            Depths land = new Depths(s);
            return new Made(land, new Sites(s + 41, land), new Noise(s + 37), new Noise(s + 38));
        });
    }

    @Override
    Realm realm(WorldInfo world, int x, int z) {
        return of(world).land.realmAt(x, z);
    }

    @Override
    int place(WorldInfo world, int x, int z) {
        return of(world).land.placeAt(x, z);
    }

    @Override
    Sites sites(WorldInfo world) {
        return of(world).sites;
    }

    @Override
    public void generateNoise(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        Made m = of(world);
        int x0 = chunkX << 4;
        int z0 = chunkZ << 4;
        int layers = Depths.ROOF / 4 + 2;
        double[][] rough = new double[layers][25];
        for (int layer = 0; layer < layers; layer++) {
            for (int g = 0; g < 25; g++) {
                rough[layer][g] = m.rough.at((x0 + g / 5 * 4) / 34.0, layer * 4 / 20.0, (z0 + g % 5 * 4) / 34.0)
                        + 0.4 * m.rough.at((x0 + g / 5 * 4) / 15.0 + 70, layer * 4 / 11.0, (z0 + g % 5 * 4) / 15.0);
            }
        }
        data.setRegion(0, 0, 0, 16, Depths.ROOF + 1, 16, Material.NETHERRACK);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                Depths.Column c = m.land.column(x0 + x, z0 + z);
                double middle = (c.floor() + c.roof()) / 2;
                double half = (c.roof() - c.floor()) / 2;
                for (int y = 1; y < Depths.ROOF; y++) {
                    double up = (y & 3) / 4.0;
                    double n = between(rough[y >> 2], x, z) * (1 - up) + between(rough[(y >> 2) + 1], x, z) * up;
                    double off = (y - middle) / half;
                    boolean solid = y <= c.floor() + 4 * n || y >= c.roof() + 8 * n || c.pillar() + 0.3 * Math.min(1, off * off) + 0.1 * n > 0.78
                            || n > 0.72 && Math.abs(off) < 0.5; // rock hanging in mid-air
                    if (!solid) {
                        data.setBlock(x, y, z, y <= Depths.LAVA ? Material.LAVA : Material.AIR);
                    }
                }
            }
        }
    }

    @Override
    public void generateSurface(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        Made m = of(world);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = (chunkX << 4) + dx;
                int z = (chunkZ << 4) + dz;
                Realm realm = m.land.realmAt(x, z);
                double patch = m.patches.at(x / 19.0, z / 19.0) + 0.3 * m.patches.at(x / 5.0 + 60, z / 5.0);
                int depth = -1;
                for (int y = Depths.ROOF - 1; y > 0; y--) {
                    if (data.getType(dx, y, dz) != Material.NETHERRACK) {
                        depth = 0;
                        continue;
                    }
                    boolean hanging = data.getType(dx, y - 1, dz) != Material.NETHERRACK;
                    if (depth >= 0 && depth < 5) {
                        boolean open = depth == 0 && data.getType(dx, y + 1, dz).isAir();
                        Material what = cover(realm, open, depth, patch, y);
                        if (what != null && !(what.hasGravity() && hanging)) {
                            data.setBlock(dx, y, dz, what);
                        }
                        depth++;
                    } else if (hanging && realm == Realm.BLACKDELTA) {
                        data.setBlock(dx, y, dz, patch > 0 ? Material.BASALT : Material.BLACKSTONE);
                    }
                }
            }
        }
    }

    /** What lies this deep under the open, or null to leave the rock bare. */
    private static Material cover(Realm realm, boolean open, int depth, double patch, int y) {
        return switch (realm) {
            case SOULVALE -> patch > 0.1 ? Material.SOUL_SAND : Material.SOUL_SOIL;
            case CRIMSONWOOD -> !open ? null : patch > 0.5 ? Material.NETHER_WART_BLOCK : Material.CRIMSON_NYLIUM;
            case WARPWOOD -> !open ? null : patch > 0.5 ? Material.WARPED_WART_BLOCK : Material.WARPED_NYLIUM;
            case BLACKDELTA -> depth == 0 && Math.abs(patch) < 0.04 ? Material.MAGMA_BLOCK : patch > 0.05 ? Material.BLACKSTONE : Material.BASALT;
            default -> y <= Depths.LAVA + 2 && depth < 2 ? patch > 0 ? Material.GRAVEL : Material.MAGMA_BLOCK
                    : depth < 3 && patch > 0.45 ? Material.SOUL_SOIL : depth < 2 && patch < -0.5 ? Material.BLACKSTONE : null;
        };
    }

    @Override
    public void generateBedrock(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int i = 0; i < 5; i++) {
                    if (i == 0 || random.nextInt(5) >= i) {
                        data.setBlock(x, i, z, Material.BEDROCK);
                        data.setBlock(x, Depths.ROOF - i, z, Material.BEDROCK);
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        Depths land = of(world).land;
        Map<Realm, Biome> biomes = Map.of(Realm.CINDERFIELDS, biome("nether_wastes"), Realm.SOULVALE, biome("soul_sand_valley"),
                Realm.CRIMSONWOOD, biome("crimson_forest"), Realm.WARPWOOD, biome("warped_forest"), Realm.BLACKDELTA, biome("basalt_deltas"));
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo w, int x, int y, int z) {
                return biomes.get(land.realmAt(x, z));
            }

            @Override
            public List<Biome> getBiomes(WorldInfo w) {
                return List.copyOf(biomes.values());
            }
        };
    }

    static Biome biome(String key) {
        return Registry.BIOME.getOrThrow(NamespacedKey.minecraft(key));
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new SitePopulator(sites(world)));
    }

    @Override
    public int getBaseHeight(WorldInfo world, Random random, int x, int z, HeightMap map) {
        return Math.max(of(world).land.heightAt(x, z), Depths.LAVA) + 1;
    }
}
