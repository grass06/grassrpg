package dev.minigame.world;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/** Turns {@link Voids} into blocks. The dragon's pillars, chorus and gateways are left to the game. */
final class EndGenerator extends RealmGenerator {

    private record Made(Voids land, Sites sites, Noise patches) {
    }

    private final Map<Long, Made> made = new ConcurrentHashMap<>();

    private Made of(WorldInfo world) {
        return made.computeIfAbsent(world.getSeed(), s -> {
            Voids land = new Voids(s);
            return new Made(land, new Sites(s + 61, land), new Noise(s + 57));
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
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = (chunkX << 4) + dx;
                int z = (chunkZ << 4) + dz;
                Voids.Column c = m.land.column(x, z);
                if (c.top() != Voids.NONE) {
                    for (int y = Math.max(2, c.bottom()); y <= c.top(); y++) {
                        data.setBlock(dx, y, dz, Material.END_STONE);
                    }
                    double patch = m.patches.at(x / 14.0, z / 14.0) + 0.4 * m.patches.at(x / 4.0 + 80, z / 4.0);
                    if (c.realm() == Realm.CRYSTALREACH && patch > 0.1) {
                        data.setBlock(dx, c.top(), dz, patch > 0.55 ? Material.AMETHYST_BLOCK : Material.CALCITE);
                        data.setBlock(dx, c.top() - 1, dz, Material.CALCITE);
                    }
                }
                if (c.highTop() != Voids.NONE) {
                    for (int y = c.highBottom(); y <= c.highTop(); y++) {
                        data.setBlock(dx, y, dz, Material.END_STONE);
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        Voids land = of(world).land;
        Map<Realm, Biome> biomes = Map.of(Realm.VOIDHEART, NetherGenerator.biome("the_end"), Realm.CHORUSGARDENS, NetherGenerator.biome("end_highlands"),
                Realm.DUSKFLATS, NetherGenerator.biome("end_midlands"), Realm.CRYSTALREACH, NetherGenerator.biome("end_barrens"),
                Realm.SHARDS, NetherGenerator.biome("small_end_islands"));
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

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new SitePopulator(sites(world)), new Crystals(of(world).land));
    }

    @Override
    public int getBaseHeight(WorldInfo world, Random random, int x, int z, HeightMap map) {
        Voids.Column c = of(world).land.column(x, z);
        return c.top() == Voids.NONE ? world.getMinHeight() : c.top() + 1;
    }

    /** Leaning spikes of amethyst in the Crystal Reach. */
    private static final class Crystals extends BlockPopulator {
        private final Voids land;

        Crystals(Voids land) {
            this.land = land;
        }

        @Override
        public void populate(WorldInfo world, Random random, int chunkX, int chunkZ, LimitedRegion region) {
            for (int n = random.nextInt(3); n > 0; n--) {
                int x = (chunkX << 4) + random.nextInt(16);
                int z = (chunkZ << 4) + random.nextInt(16);
                Voids.Column c = land.column(x, z);
                if (c.realm() != Realm.CRYSTALREACH || c.top() == Voids.NONE || region.getType(x, c.top() + 1, z) != Material.AIR) {
                    continue;
                }
                int high = 4 + random.nextInt(random.nextInt(4) == 0 ? 14 : 5);
                double lean = random.nextDouble() * Math.PI * 2;
                for (int i = -2; i <= high; i++) {
                    double r = (high / 7.0 + 0.7) * (1 - Math.max(0, i) / (high + 1.0));
                    int cx = (int) Math.round(x + Math.cos(lean) * i * 0.3);
                    int cz = (int) Math.round(z + Math.sin(lean) * i * 0.3);
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            if (Math.hypot(dx, dz) <= r && region.isInRegion(cx + dx, c.top() + i, cz + dz)) {
                                region.setType(cx + dx, c.top() + i, cz + dz, random.nextInt(9) == 0 ? Material.PURPLE_STAINED_GLASS : Material.AMETHYST_BLOCK);
                            }
                        }
                    }
                }
            }
        }
    }
}
