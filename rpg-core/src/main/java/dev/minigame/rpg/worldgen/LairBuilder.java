package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import org.bukkit.Axis;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Orientable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Puts up the lairs of bandits, wolves and the colossus. They're laid on top of the land as it is:
 * only plants give way, nothing is dug, and there has to be open, natural, fairly level ground with no
 * trace of players anywhere near. Each tent and stone stands at the height of its own patch of ground.
 */
public final class LairBuilder {

    /** Blocks from the centre that a lair takes up. */
    public static final int REACH = 11;
    /** Nothing players made may lie within this many blocks. */
    public static final int CLEARANCE = 24;
    private static final int MAX_SLOPE = 9;

    public enum Shape { CAMP, GREAT_CAMP, DEN, GREAT_DEN, CIRCLE }

    /** @param chest where its treasure goes */
    public record Built(Location centre, Location chest) {
    }

    private final World world;
    private final int cx;
    private final int cz;
    private final Random rng;
    /** Height of the ground's top block, by column. */
    private final Map<Long, Integer> ground = new HashMap<>();

    private LairBuilder(World world, int cx, int cz, long seed) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        this.rng = new Random(seed);
    }

    /** Builds a lair if the land allows. All chunks within {@link #CLEARANCE} must be loaded. */
    public static Optional<Built> build(World world, int cx, int cz, Shape shape, long seed) {
        LairBuilder b = new LairBuilder(world, cx, cz, seed);
        return b.survey() ? Optional.of(b.build(shape)) : Optional.empty();
    }

    private boolean survey() {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int dx = -CLEARANCE; dx <= CLEARANCE; dx++) {
            for (int dz = -CLEARANCE; dz <= CLEARANCE; dz++) {
                boolean inside = Math.abs(dx) <= REACH && Math.abs(dz) <= REACH;
                if (!inside && ((dx | dz) & 1) != 0) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                Site.Surface s = Site.surface(world, x, z, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES));
                if (s == null || s.kind() == Kind.BUILT || s.kind() == Kind.PROTECTED || inside && s.kind() != Kind.GROUND) {
                    return false;
                }
                if (inside) {
                    ground.put(key(dx, dz), s.y());
                    min = Math.min(min, s.y());
                    max = Math.max(max, s.y());
                }
            }
        }
        return max - min <= MAX_SLOPE && patch(0, 0, 3, 2).isPresent();
    }

    private static long key(int dx, int dz) {
        return (long) dx << 32 | dz & 0xFFFFFFFFL;
    }

    /** The floor height for something {@code radius} around dx, dz, if the ground there is level and clear of trees. */
    private Optional<Integer> patch(int dx, int dz, int radius, int slope) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int x = dx - radius; x <= dx + radius; x++) {
            for (int z = dz - radius; z <= dz + radius; z++) {
                Integer y = ground.get(key(x, z));
                if (y == null) {
                    return Optional.empty();
                }
                min = Math.min(min, y);
                max = Math.max(max, y);
                for (int up = 1; up <= 4; up++) {
                    if (Site.kind(at(x, y + up, z)) == Kind.TREE) {
                        return Optional.empty();
                    }
                }
            }
        }
        return max - min <= slope ? Optional.of(max + 1) : Optional.empty();
    }

    private Block at(int dx, int y, int dz) {
        return world.getBlockAt(cx + dx, y, cz + dz);
    }

    private Block put(int dx, int y, int dz, Material what) {
        Block b = at(dx, y, dz);
        Kind kind = Site.kind(b);
        if (kind == Kind.AIR || kind == Kind.PLANT) {
            b.setType(what, false);
            // Half of a tall plant must not be left hanging.
            Block over = b.getRelative(BlockFace.UP);
            if (Site.kind(over) == Kind.PLANT) {
                over.setType(Material.AIR, false);
            }
        }
        return b;
    }

    /** Fills in under a floor that stands clear of lower ground. */
    private void footing(int dx, int floor, int dz, Material what) {
        Integer y = ground.get(key(dx, dz));
        for (int i = y == null ? floor : y + 1; i < floor; i++) {
            put(dx, i, dz, what);
        }
    }

    private Built build(Shape shape) {
        int floor = patch(0, 0, 3, 2).orElseThrow();
        Block chest = switch (shape) {
            case CAMP -> camp(floor, false);
            case GREAT_CAMP -> camp(floor, true);
            case DEN -> den(floor, 4);
            case GREAT_DEN -> den(floor, 5);
            case CIRCLE -> circle(floor);
        };
        int standY = ground.get(key(0, shape == Shape.CAMP || shape == Shape.GREAT_CAMP ? 2 : 5)) + 1;
        return new Built(new Location(world, cx + 0.5, standY, cz + (shape == Shape.CAMP || shape == Shape.GREAT_CAMP ? 2.5 : 5.5)), chest.getLocation());
    }

    // ------------------------------------------------------------------ bandits

    private Block camp(int floor, boolean great) {
        footing(0, floor, 0, Material.COARSE_DIRT);
        put(0, floor, 0, Material.CAMPFIRE);
        int[][] seats = {{2, 0}, {-2, 0}, {0, -2}};
        for (int[] s : seats) {
            int y = ground.get(key(s[0], s[1])) + 1;
            Block log = put(s[0], y, s[1], Material.STRIPPED_SPRUCE_LOG);
            if (log.getBlockData() instanceof Orientable o) {
                o.setAxis(s[0] == 0 ? Axis.X : Axis.Z);
                log.setBlockData(o, false);
            }
        }
        Material cloth = great ? Material.RED_WOOL : new Material[] {Material.BROWN_WOOL, Material.GRAY_WOOL, Material.LIGHT_GRAY_WOOL}[rng.nextInt(3)];
        int[][] tents = {{-7, -1, 1, 0}, {7, 1, -1, 0}, {-1, -8, 0, 1}, {2, 8, 0, -1}};
        for (int i = 0; i < tents.length; i++) {
            if (great || i != 3) {
                tent(tents[i][0], tents[i][1], tents[i][2], tents[i][3], cloth);
            }
        }
        for (int[] p : new int[][] {{-9, -9}, {9, -9}, {-9, 9}, {9, 9}, {9, -4}, {-9, 5}}) {
            patch(p[0], p[1], 0, 0).ifPresent(y -> {
                put(p[0], y, p[1], Material.SPRUCE_FENCE);
                put(p[0], y + 1, p[1], Material.SPRUCE_FENCE);
                put(p[0], y + 2, p[1], rng.nextInt(3) == 0 ? Material.SKELETON_SKULL : Material.TORCH);
            });
        }
        patch(4, -4, 0, 0).ifPresent(y -> {
            put(4, y, -4, Material.BARREL);
            put(5, ground.get(key(5, -4)) + 1, -4, Material.HAY_BLOCK);
        });
        return chest(3, 3);
    }

    /** A 5x5 tent whose open end looks along (fx, fz). */
    private void tent(int tx, int tz, int fx, int fz, Material cloth) {
        Optional<Integer> room = patch(tx, tz, 2, 2);
        if (room.isEmpty()) {
            return;
        }
        int y = room.get();
        for (int along = -2; along <= 2; along++) {
            for (int side = -2; side <= 2; side++) {
                int dx = tx + fx * along - fz * side;
                int dz = tz + fz * along + fx * side;
                footing(dx, y, dz, Material.COARSE_DIRT);
                int off = Math.abs(side);
                put(dx, y + 2 - off, dz, cloth);
                if (along == -2) {
                    for (int h = 0; h < 2 - off; h++) {
                        put(dx, y + h, dz, cloth);
                    }
                } else if (along == -1 && side == 0) {
                    put(dx, y, dz, Material.HAY_BLOCK);
                }
            }
        }
    }

    private Block chest(int dx, int dz) {
        int y = ground.get(key(dx, dz)) + 1;
        return put(dx, y, dz, Material.CHEST);
    }

    // ------------------------------------------------------------------ wolves

    private static final Material[] ROCK = {Material.STONE, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.ANDESITE, Material.STONE};

    /** A hollow mound of rock that opens to the south, with gnawed bones about. */
    private Block den(int floor, int size) {
        int back = -2;
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                for (int h = 0; h <= size; h++) {
                    double d = Math.sqrt(dx * dx + dz * dz + h * h * 1.6);
                    boolean mouth = dz > 0 && Math.abs(dx) <= 1 && h <= 2;
                    if (d <= size + 0.3 && d > size - 1.5 && !mouth) {
                        if (h == 0) {
                            footing(dx, floor, dz + back, ROCK[rng.nextInt(ROCK.length)]);
                        }
                        put(dx, floor + h, dz + back, ROCK[rng.nextInt(ROCK.length)]);
                    }
                }
            }
        }
        for (int i = 0; i < size * 2; i++) {
            int dx = rng.nextInt(15) - 7;
            int dz = 3 + rng.nextInt(7);
            patch(dx, dz, 0, 0).ifPresent(y -> {
                Block bone = put(dx, y, dz, Material.BONE_BLOCK);
                if (bone.getBlockData() instanceof Orientable o) {
                    o.setAxis(rng.nextBoolean() ? Axis.X : Axis.Z);
                    bone.setBlockData(o, false);
                }
            });
        }
        return chest(0, back - size + 2);
    }

    // ------------------------------------------------------------------ the colossus

    private Block circle(int floor) {
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            int dx = (int) Math.round(Math.cos(a) * 9);
            int dz = (int) Math.round(Math.sin(a) * 9);
            Integer y = ground.get(key(dx, dz));
            if (y == null || patch(dx, dz, 0, 0).isEmpty()) {
                continue;
            }
            int height = 3 + rng.nextInt(3);
            for (int h = 1; h <= height; h++) {
                put(dx, y + h, dz, h == height ? Material.CHISELED_STONE_BRICKS
                        : rng.nextBoolean() ? Material.MOSSY_STONE_BRICKS : Material.CRACKED_STONE_BRICKS);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                footing(dx, floor, dz, Material.MOSSY_STONE_BRICKS);
                put(dx, floor, dz, dx == 0 && dz == 0 ? Material.CHISELED_STONE_BRICKS : Material.MOSSY_STONE_BRICKS);
            }
        }
        Block chest = put(0, floor + 1, 0, Material.CHEST);
        if (chest.getBlockData() instanceof Directional d) {
            d.setFacing(BlockFace.SOUTH);
            chest.setBlockData(d, false);
        }
        return chest;
    }
}
