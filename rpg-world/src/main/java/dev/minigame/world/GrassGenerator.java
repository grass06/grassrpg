package dev.minigame.world;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns {@link Land} into blocks: the rock and water, the caves, what covers the ground, the roads and
 * the plaza. Ores, plants, animals and structures are left to the game, which goes by the biomes.
 */
final class GrassGenerator extends ChunkGenerator {

    private static final Material[] BANDS = {Material.TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.TERRACOTTA,
            Material.YELLOW_TERRACOTTA, Material.TERRACOTTA, Material.BROWN_TERRACOTTA, Material.RED_TERRACOTTA, Material.ORANGE_TERRACOTTA,
            Material.TERRACOTTA, Material.WHITE_TERRACOTTA, Material.LIGHT_GRAY_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.RED_TERRACOTTA};
    /** Floating islands never come closer to the ground than this. */
    private static final int ISLE_GAP = 25;

    /** Everything worked out once per seed. */
    private record Made(Land land, Noise tunnelA, Noise tunnelB, Noise halls, Noise patches) {
    }

    private final Map<Long, Made> made = new ConcurrentHashMap<>();

    private Made of(WorldInfo world) {
        return made.computeIfAbsent(world.getSeed(), s -> new Made(new Land(s), new Noise(s + 101), new Noise(s + 102),
                new Noise(s + 103), new Noise(s + 104)));
    }

    Land land(WorldInfo world) {
        return of(world).land;
    }

    // ------------------------------------------------------------------ rock, water and caves

    @Override
    public void generateNoise(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        Made m = of(world);
        int x0 = chunkX << 4;
        int z0 = chunkZ << 4;
        int bottom = data.getMinHeight();
        Land.Column[] columns = new Land.Column[256];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < 256; i++) {
            columns[i] = m.land.column(x0 + (i >> 4), z0 + (i & 15));
            lowest = Math.min(lowest, columns[i].height());
            highest = Math.max(highest, columns[i].height());
        }
        data.setRegion(0, bottom, 0, 16, 0, 16, Material.DEEPSLATE);
        data.setRegion(0, 0, 0, 16, lowest + 1, 16, Material.STONE);
        for (int i = 0; i < 256; i++) {
            Land.Column c = columns[i];
            int x = i >> 4;
            int z = i & 15;
            for (int y = lowest + 1; y <= c.height(); y++) {
                data.setBlock(x, y, z, Material.STONE);
            }
            for (int y = 0; y < 8; y++) { // the two kinds of rock run into each other
                if ((Land.hash(y, c.x(), c.z()) & 7) >= y) {
                    data.setBlock(x, y, z, Material.DEEPSLATE);
                }
            }
            for (int y = c.height() + 1; y <= (c.crater() ? Land.CRATER_LAVA : Land.WATER); y++) {
                data.setBlock(x, y, z, c.crater() ? Material.LAVA : Material.WATER);
            }
            if (c.isle()) {
                for (int y = Math.max(c.isleBottom(), c.height() + ISLE_GAP); y <= c.isleTop(); y++) {
                    data.setBlock(x, y, z, Material.STONE);
                }
            }
        }
        caves(m, columns, x0, z0, bottom, highest, data);
    }

    private static void caves(Made m, Land.Column[] columns, int x0, int z0, int bottom, int highest, ChunkData data) {
        int from = bottom + 5;
        int layers = (Math.min(highest, 150) - from) / 4 + 2;
        double[][] open = new double[layers][25]; // above 0 is air
        for (int layer = 0; layer < layers; layer++) {
            int y = from + layer * 4;
            double hallsAt = 0.5 + 0.35 * Land.smooth(0, 60, y); // great halls lie deep down; higher up there are only tunnels
            for (int g = 0; g < 25; g++) {
                int x = x0 + g / 5 * 4;
                int z = z0 + g % 5 * 4;
                double a = m.tunnelA.at(x / 62.0, y / 38.0, z / 62.0);
                double b = m.tunnelB.at(x / 62.0, y / 38.0, z / 62.0);
                double tunnel = 0.0085 - (a * a + b * b);
                double hall = m.halls.at(x / 78.0, y / 34.0, z / 78.0) - hallsAt;
                open[layer][g] = Math.max(tunnel * 40, hall * 3);
            }
        }
        for (int i = 0; i < 256; i++) {
            Land.Column c = columns[i];
            int x = i >> 4;
            int z = i & 15;
            int roof = c.crater() ? 60 : c.open() ? c.height() : c.height() - (c.wet() ? 12 : 9);
            for (int y = from; y <= roof && (y - from) / 4 + 1 < layers; y++) {
                int layer = (y - from) / 4;
                double up = ((y - from) & 3) / 4.0;
                if (between(open[layer], x, z) * (1 - up) + between(open[layer + 1], x, z) * up > 0) {
                    data.setBlock(x, y, z, y < bottom + 10 ? Material.LAVA : Material.CAVE_AIR);
                }
            }
        }
    }

    /** A value at block x, z of a chunk, from a grid with one every four blocks. */
    private static double between(double[] grid, int x, int z) {
        int g = (x >> 2) * 5 + (z >> 2);
        double fx = (x & 3) / 4.0;
        double fz = (z & 3) / 4.0;
        return (grid[g] * (1 - fz) + grid[g + 1] * fz) * (1 - fx) + (grid[g + 5] * (1 - fz) + grid[g + 6] * fz) * fx;
    }

    @Override
    public void generateBedrock(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        int bottom = data.getMinHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 5; y++) {
                    if (y == 0 || random.nextInt(5) >= y) {
                        data.setBlock(x, bottom + y, z, Material.BEDROCK);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ what covers the ground

    @Override
    public void generateSurface(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        Made m = of(world);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = (chunkX << 4) + dx;
                int z = (chunkZ << 4) + dz;
                Land.Column c = m.land.column(x, z);
                int steep = Math.max(Math.abs(m.land.heightAt(x + 1, z) - m.land.heightAt(x - 1, z)),
                        Math.abs(m.land.heightAt(x, z + 1) - m.land.heightAt(x, z - 1)));
                cover(m, c, steep, dx, dz, data);
                if (c.isle()) {
                    for (int y = c.isleTop(); y > Math.max(c.isleTop() - 4, Math.max(c.isleBottom(), c.height() + ISLE_GAP) - 1); y--) {
                        data.setBlock(dx, y, dz, y == c.isleTop() ? Material.GRASS_BLOCK : Material.DIRT);
                    }
                }
                road(m.land, c, dx, dz, data);
                if (Math.hypot(x, z) <= Land.PLAZA_RADIUS + 1) {
                    for (int dy = 0; dy <= Plaza.HEIGHT; dy++) {
                        BlockData b = Plaza.block(x, dy, z, Land.hash(9, x, z));
                        if (b != null) {
                            data.setBlock(dx, Land.PLAZA_Y + dy, dz, b);
                        }
                    }
                }
            }
        }
    }

    private static void cover(Made m, Land.Column c, int steep, int dx, int dz, ChunkData data) {
        int top = c.height();
        if (data.getType(dx, top, dz) != Material.STONE || c.crater()) {
            return; // a cave's mouth
        }
        double patch = m.patches.at(c.x() / 23.0, c.z() / 23.0) + 0.35 * m.patches.at(c.x() / 5.0 + 90, c.z() / 5.0);
        String biome = c.biome();
        if (biome.endsWith("badlands")) {
            if (c.realm() == Realm.ASHLANDS) {
                ashes(top, steep, patch, dx, dz, data);
            } else {
                painted(top, steep, patch, biome.startsWith("wooded"), dx, dz, data);
            }
            return;
        }
        boolean sandy = biome.equals("desert");
        Material first;
        Material under;
        if (c.wet()) {
            first = under = c.realm() == Realm.MISTFEN ? patch > 0.2 ? Material.CLAY : Material.MUD
                    : patch > 0.35 ? Material.CLAY : patch > -0.1 ? Material.SAND : top < 52 ? Material.GRAVEL : Material.DIRT;
        } else if (sandy || biome.endsWith("beach")) {
            first = under = Material.SAND;
        } else if (biome.equals("stony_peaks")) {
            first = under = patch > 0.3 ? Material.CALCITE : patch < -0.35 ? Material.GRAVEL : Material.STONE;
        } else if (biome.endsWith("_peaks") || biome.equals("snowy_slopes")) {
            first = under = steep >= 5 ? Material.STONE : patch > 0.4 && biome.equals("frozen_peaks") ? Material.PACKED_ICE : Material.SNOW_BLOCK;
        } else if (steep >= 5) {
            first = patch > 0.2 ? Material.ANDESITE : Material.STONE;
            under = Material.STONE;
        } else {
            first = patch <= 0.45 ? Material.GRASS_BLOCK : switch (c.realm()) {
                case MISTFEN -> Material.MUD;
                case ELDERWOOD, GLOOMWOOD -> Material.PODZOL;
                case HIGHLANDS -> Material.COARSE_DIRT;
                default -> Material.GRASS_BLOCK;
            };
            under = Material.DIRT;
        }
        int deep = sandy ? 5 : 3 + (int) (Land.hash(3, c.x(), c.z()) & 1);
        for (int i = 0; i <= deep; i++) {
            if (data.getType(dx, top - i, dz) != Material.STONE) {
                return; // don't hang earth from a cave's roof
            }
            Material what = i == 0 ? first : under;
            if (what.hasGravity() && data.getType(dx, top - i - 1, dz) != Material.STONE) {
                what = Material.SANDSTONE;
            }
            data.setBlock(dx, top - i, dz, what);
        }
        for (int i = deep + 1; sandy && i <= deep + 4 && data.getType(dx, top - i, dz) == Material.STONE; i++) {
            data.setBlock(dx, top - i, dz, Material.SANDSTONE);
        }
    }

    /** Dark rock with glowing cracks, most of them on the mountain itself. */
    private static void ashes(int top, int steep, double patch, int dx, int dz, ChunkData data) {
        boolean mountain = top > 98;
        Material first = Math.abs(patch - 0.1) < (mountain ? 0.035 : 0.012) ? Material.MAGMA_BLOCK
                : mountain || steep >= 4 ? patch > 0.15 ? Material.BLACKSTONE : Material.BASALT
                : patch > 0.4 ? Material.COARSE_DIRT : patch > 0.05 ? Material.TUFF : patch > -0.35 ? Material.BLACKSTONE : Material.GRAVEL;
        Material under = first == Material.GRAVEL || first == Material.COARSE_DIRT ? Material.TUFF
                : first == Material.MAGMA_BLOCK ? Material.BASALT : first;
        for (int i = 0; i < 6 && data.getType(dx, top - i, dz) == Material.STONE; i++) {
            boolean held = data.getType(dx, top - i - 1, dz) == Material.STONE;
            data.setBlock(dx, top - i, dz, i == 0 && (held || !first.hasGravity()) ? first : under);
        }
    }

    /** Layers of coloured clay, the same colour at the same height all over, with red sand where it's level. */
    private static void painted(int top, int steep, double patch, boolean wooded, int dx, int dz, ChunkData data) {
        for (int i = 0; i < 48 && top - i > 60 && data.getType(dx, top - i, dz) == Material.STONE; i++) {
            data.setBlock(dx, top - i, dz, BANDS[Math.floorMod(top - i + (int) Math.round(patch), BANDS.length)]);
        }
        if (steep < 4) {
            boolean held = !data.getType(dx, top - 1, dz).isAir();
            data.setBlock(dx, top, dz, wooded ? patch > 0.2 ? Material.COARSE_DIRT : Material.GRASS_BLOCK
                    : held ? Material.RED_SAND : Material.RED_SANDSTONE);
        }
    }

    // ------------------------------------------------------------------ roads

    private static void road(Land land, Land.Column c, int dx, int dz, ChunkData data) {
        double side = land.road(c.x(), c.z());
        if (side == Double.MAX_VALUE) {
            return;
        }
        int along = land.roadAlong(c.x(), c.z());
        double off = Math.abs(side);
        long dice = Land.hash(5, c.x(), c.z());
        int top = c.height();
        if (top < Land.WATER) {
            if (off > 2.5) {
                return;
            }
            data.setBlock(dx, Land.WATER + 1, dz, Material.SPRUCE_PLANKS);
            if (off > 1.5) {
                boolean post = along % 8 == 0;
                data.setBlock(dx, Land.WATER + 2, dz, post ? Material.SPRUCE_LOG : Material.SPRUCE_FENCE);
                if (post) {
                    data.setBlock(dx, Land.WATER + 3, dz, Material.LANTERN);
                    for (int y = Land.WATER; y > top; y--) {
                        data.setBlock(dx, y, dz, Material.SPRUCE_LOG);
                    }
                }
            }
            return;
        }
        if (data.getType(dx, top, dz).isAir() || data.getType(dx, top - 1, dz).isAir()) {
            return;
        }
        if (off <= 1.6 || off <= 2.4 && (dice & 1) == 0) {
            data.setBlock(dx, top, dz, switch ((int) (dice >>> 8 & 7)) {
                case 0, 1 -> Material.GRAVEL;
                case 2 -> Material.COARSE_DIRT;
                case 3 -> Material.COBBLESTONE;
                default -> Material.DIRT_PATH;
            });
        } else if (along % 32 == 0 && side > 3 && side <= 4 && along > Land.PLAZA_RADIUS + 5) {
            data.setBlock(dx, top + 1, dz, Material.COBBLESTONE_WALL);
            data.setBlock(dx, top + 2, dz, Material.SPRUCE_FENCE);
            data.setBlock(dx, top + 3, dz, Material.SPRUCE_FENCE);
            data.setBlock(dx, top + 4, dz, Material.LANTERN);
        }
    }

    // ------------------------------------------------------------------ the rest

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        return new LandBiomes(land(world));
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new Landmarks(land(world)));
    }

    @Override
    public int getBaseHeight(WorldInfo world, Random random, int x, int z, HeightMap map) {
        Land.Column c = land(world).column(x, z);
        boolean floor = map == HeightMap.OCEAN_FLOOR || map == HeightMap.OCEAN_FLOOR_WG;
        return (floor || c.crater() ? c.height() : Math.max(c.height(), Land.WATER)) + 1;
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return spawn(world);
    }

    /** In front of the stone, looking at it. */
    static Location spawn(World world) {
        return new Location(world, 0.5, Land.PLAZA_Y + 1, 6.5, 180, 0);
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

    @Override
    public boolean shouldGenerateStructures() {
        return true;
    }
}
