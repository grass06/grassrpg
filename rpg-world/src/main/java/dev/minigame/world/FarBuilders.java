package dev.minigame.world;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.loot.LootTables;

/** What stands in the Nether and the End; drawn the same way as everything in {@link Builders}. */
final class FarBuilders {

    private FarBuilders() {
    }

    /** A fortress on legs: a hall with bridges leaving it on all four sides, and cages where blazes are bred. */
    static void infernalKeep(Works w) {
        String brick = "nether_bricks*6|cracked_nether_bricks|red_nether_bricks";
        w.air(-12, 1, -12, 12, 18, 12);
        w.box(-10, -1, -10, 10, 0, 10, brick);
        for (int x = -10; x <= 10; x += 5) {
            for (int z = -10; z <= 10; z += 5) {
                w.foot(x, -2, z, "nether_bricks");
            }
        }
        // Bridges that end over nothing in particular.
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 10; i <= 20; i++) {
                for (int side = -2; side <= 2; side++) {
                    w.air(side, 1, s * i, side, 5, s * i);
                    w.air(s * i, 1, side, s * i, 5, side);
                    w.put(side, 0, s * i, brick);
                    w.put(s * i, 0, side, brick);
                    if (Math.abs(side) == 2) {
                        w.put(side, 1, s * i, i % 4 == 0 ? "nether_bricks" : "nether_brick_fence");
                        w.put(s * i, 1, side, i % 4 == 0 ? "nether_bricks" : "nether_brick_fence");
                        if (i % 5 == 0) {
                            w.foot(side, -1, s * i, "nether_bricks");
                            w.foot(s * i, -1, side, "nether_bricks");
                        }
                    }
                }
            }
        }
        w.walls(-9, 1, -9, 9, 9, 9, brick);
        w.box(-9, 10, -9, 9, 10, 9, brick);
        for (int i = -10; i <= 10; i++) {
            for (int s = -1; s <= 1; s += 2) {
                w.put(i, 10, s * 10, "nether_brick_stairs[facing=" + (s < 0 ? "south" : "north") + ",half=top]");
                w.put(s * 10, 10, i, "nether_brick_stairs[facing=" + (s < 0 ? "east" : "west") + ",half=top]");
                w.put(i, 11, s * 10, (i & 1) == 0 ? "nether_bricks" : "nether_brick_slab");
                w.put(s * 10, 11, i, (i & 1) == 0 ? "nether_bricks" : "nether_brick_slab");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            w.air(-1, 1, s * 9, 1, 4, s * 9);
            w.air(s * 9, 1, -1, s * 9, 4, 1);
            for (int c = -6; c <= 6; c += 12) {
                w.box(s * 9, 3, c, s * 9, 6, c, "nether_brick_fence");
                w.box(c, 3, s * 9, c, 6, s * 9, "nether_brick_fence");
                w.box(s * 4, 1, c / 2 * 2 / 3, s * 4, 9, c / 2 * 2 / 3, "polished_basalt");
            }
        }
        // The garden, sunk into the floor of one corner; a fire in the middle.
        w.box(-8, 0, 5, -5, 0, 8, "soul_sand");
        w.box(-8, 1, 5, -5, 1, 8, "nether_wart[age=3]|nether_wart[age=2]|nether_wart[age=1]");
        w.box(-1, 0, -1, 1, 0, 1, "magma_block");
        w.put(0, 0, 0, "netherrack");
        w.put(0, 1, 0, "fire");
        for (int c = -6; c <= 6; c += 12) {
            w.put(c, 9, -6, "lantern[hanging=true]");
            w.put(c, 9, 6, "lantern[hanging=true]");
        }
        w.spawner(7, 1, 7, EntityType.WITHER_SKELETON);
        w.treasure("south");
        w.loot(7, 1, -7, "south", LootTables.NETHER_BRIDGE);
        w.loot(-7, 1, -7, "south", LootTables.NETHER_BRIDGE);
        // Up to the roof, where the cages are.
        for (int y = 1; y <= 10; y++) {
            w.put(8, y, 0, "ladder[facing=west]");
            w.put(8, y, -2, "nether_bricks");
        }
        w.box(9, 1, 0, 9, 9, 0, brick);
        w.box(8, 1, -2, 8, 10, -2, brick);
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 6 - 2, 11, -6, s * 6 + 2, 11, -2, "nether_bricks");
            for (int x = -2; x <= 2; x += 4) {
                for (int z = -6; z <= -2; z += 4) {
                    w.box(s * 6 + x, 12, z, s * 6 + x, 15, z, "nether_bricks");
                }
            }
            w.box(s * 6 - 2, 16, -6, s * 6 + 2, 16, -2, "nether_brick_slab");
            w.spawner(s * 6, 12, -4, EntityType.BLAZE);
        }
    }

    /** A treasury of blackstone and gold, half given back to the forest. */
    static void gildedHall(Works w) {
        String stone = "polished_blackstone_bricks*4|cracked_polished_blackstone_bricks*2|blackstone*2|gilded_blackstone";
        w.pad(-13, -15, 13, 15, 22, "blackstone*3|polished_blackstone*2|basalt", "blackstone|basalt");
        w.walls(-9, 1, -12, 9, 10, 8, stone);
        w.box(-8, 0, -11, 8, 0, 7, "polished_blackstone*4|gilded_blackstone|chiseled_polished_blackstone");
        for (int i = 0; i < 4; i++) { // a stepped roof, fallen in at the front
            for (int x = -9 + i * 2; x <= 9 - i * 2; x++) {
                for (int z = -12 + i * 2; z <= 8 - i * 2; z++) {
                    if (z < 0 || w.rng.nextInt(4) == 0) {
                        boolean rim = x <= -8 + i * 2 || x >= 8 - i * 2 || z <= -11 + i * 2 || z >= 7 - i * 2;
                        if (rim || i == 3) {
                            w.put(x, 11 + i, z, stone);
                        }
                    }
                }
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int z = -10; z <= 6; z += 4) {
                w.box(s * 6, 1, z, s * 6, 10, z, "polished_basalt");
                w.put(s * 6, 1, z, "gold_block|chiseled_polished_blackstone*2");
                w.box(s * 10, 0, z, s * 10, 8, z, stone);
                w.foot(s * 10, -1, z, "blackstone");
                w.put(s * 10, 9, z, "polished_blackstone_brick_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
            }
            w.box(s * 3, 1, 12, s * 3, 7, 12, "polished_basalt");
            w.put(s * 3, 8, 12, "shroomlight");
        }
        w.air(-2, 1, 8, 2, 6, 8);
        w.put(-2, 6, 8, "polished_blackstone_brick_stairs[facing=west,half=top]");
        w.put(2, 6, 8, "polished_blackstone_brick_stairs[facing=east,half=top]");
        w.approach(2, 15, "polished_blackstone_bricks|blackstone");
        // The great snout on the back wall.
        w.box(-3, 2, -11, 3, 7, -11, "gold_block|gilded_blackstone*2");
        w.box(-1, 3, -10, 1, 4, -10, "gold_block");
        w.put(-2, 6, -10, "shroomlight");
        w.put(2, 6, -10, "shroomlight");
        w.treasure("south");
        w.loot(-8, 1, -10, "east", LootTables.BASTION_TREASURE);
        w.loot(8, 1, -6, "west", LootTables.BASTION_BRIDGE);
        w.loot(8, 1, 2, "west", LootTables.BASTION_OTHER);
        w.put(-4, 1, -9, "gold_block");
        w.put(4, 1, -9, "gold_block");
        w.put(0, 10, -4, "iron_chain");
        w.put(0, 9, -4, "lantern[hanging=true]");
    }

    /** What's left of something that died here long ago, lying on its belly. */
    static void bones(Works w) {
        w.roundPad(8, 14, "soul_soil*3|soul_sand*2|bone_block", "soul_soil");
        for (int z = -18; z <= 8; z++) { // the spine, sinking towards the tail
            int y = (int) Math.round(9 - Math.pow(Math.abs(z - 1) / 8.0, 2) * 1.6);
            w.box(0, y, z, 0, y, z, "bone_block[axis=z]");
            if (Math.floorMod(z, 3) == 0) {
                w.put(0, y + 1, z, "bone_block");
            }
            if (Math.floorMod(z, 4) == 0 && z > -13) {
                double wide = 7.5 * Math.sqrt(1 - Math.pow((z + 2) / 13.0, 2));
                boolean broken = w.rng.nextInt(4) == 0;
                for (int s = -1; s <= 1; s += 2) {
                    for (double a = 0; a <= Math.PI * (broken && s > 0 ? 0.45 : 0.95); a += 0.06) {
                        int x = (int) Math.round(s * Math.sin(a) * wide);
                        int ry = (int) Math.round(y - (1 - Math.cos(a)) / 2 * (y + 2));
                        w.put(x, ry, z, "bone_block");
                    }
                }
            }
        }
        // The skull: a box with eyes, a nose and teeth, big enough to walk into.
        for (int x = -4; x <= 4; x++) {
            for (int y = 1; y <= 9; y++) {
                for (int z = 9; z <= 17; z++) {
                    boolean shell = Math.abs(x) == 4 || y == 9 || y == 1 || z == 9 || z == 17;
                    boolean corner = Math.abs(x) == 4 && (y == 9 || z == 17 || z == 9) || y == 9 && (z == 9 || z == 17);
                    if (corner) {
                        continue;
                    }
                    w.put(x, y, z, shell ? "bone_block" : "air");
                }
                w.foot(x, 0, 9 + (y - 1) % 9, "soul_soil");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            w.air(s * 2 - 1 + (s < 0 ? 0 : 0), 6, 17, s * 2 + (s < 0 ? 0 : 1), 7, 17);
            w.put(s * 2, 5, 16, "soul_lantern");
        }
        w.air(0, 4, 17, 0, 4, 17);
        w.air(-2, 1, 17, 2, 3, 17);
        for (int x = -2; x <= 2; x += 2) {
            w.put(x, 3, 17, "bone_block");
        }
        w.box(-3, 0, 10, 3, 0, 18, "soul_soil");
        w.approach(2, 18, "soul_soil");
        w.air(-3, 1, 10, 3, 4, 16);
        w.treasure("south");
        w.loot(-3, 1, 11, "east", LootTables.NETHER_BRIDGE);
        w.put(3, 1, 11, "soul_campfire");
        w.put(6, 1, 0, "wither_skeleton_skull");
        w.foot(6, 0, 0, "soul_soil");
    }

    /** A slender tower of purpur with a wide crown. */
    static void purpurSpire(Works w) {
        String wall = "purpur_block*4|end_stone_bricks";
        w.roundPad(9.4, 34, "end_stone_bricks*2|end_stone*3|purpur_block", "end_stone");
        for (int y = 1; y <= 28; y++) {
            boolean crown = y >= 20 && y <= 27;
            double r = crown ? 7.4 : 5.2 - y * 0.03;
            if (y == 19 || y == 28) {
                w.disc(0, y, 0, 7.4, wall);
            } else {
                w.ring(0, y, 0, r - 1.1, r, wall);
            }
            if (y == 7 || y == 13) {
                w.disc(0, y, 0, 4.2, "purpur_block|end_stone_bricks");
            }
            if (y == 10 || y == 16 || y == 23 || y == 24) {
                for (int k = 0; k < 4; k++) {
                    int d = (int) Math.round(r - 0.6);
                    w.put(k == 0 ? d : k == 1 ? -d : 0, y, k == 2 ? d : k == 3 ? -d : 0, "magenta_stained_glass");
                }
            }
        }
        w.ring(0, 18, 0, 4.4, 6.4, wall);
        w.ring(0, 29, 0, 6.4, 7.4, "purpur_slab");
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 7);
            int z = (int) Math.round(Math.sin(a) * 7);
            w.box(x, 20, z, x, 30, z, "purpur_pillar");
            w.put(x, 31, z, "end_rod");
        }
        for (int i = 0; i < 6; i++) {
            w.disc(0, 29 + i, 0, 3.4 - i * 0.6, "purpur_block");
        }
        w.put(0, 35, 0, "end_rod");
        w.air(-1, 1, 3, 1, 3, 6);
        w.approach(1, 9, "end_stone_bricks");
        for (int y = 1; y <= 19; y++) {
            w.put(3, y, 0, "ladder[facing=west]");
            w.put(4, y, 0, "purpur_block");
        }
        for (int y : new int[] {6, 12, 18, 27}) {
            w.put(0, y, 1, "end_rod[facing=down]");
        }
        w.treasure("south");
        w.loot(-3, 8, 0, "east", LootTables.END_CITY_TREASURE);
        w.loot(-5, 20, 0, "east", LootTables.END_CITY_TREASURE);
        w.put(4, 20, -3, "ender_chest[facing=west]");
        w.creature(0, 8, -2, EntityType.SHULKER);
        w.creature(-1, 14, 2, EntityType.SHULKER);
        w.creature(-4, 20, 3, EntityType.SHULKER);
        w.creature(3, 20, 4, EntityType.SHULKER);
    }

    /** A ship at anchor over the rocks. The wings in its cabin are the only ones there are. */
    static void voidShip(Works w) {
        String hull = "purpur_block*4|purpur_pillar|end_stone_bricks";
        for (int z = -13; z <= 14; z++) {
            double t = z < 0 ? z / 13.0 : z / 14.0;
            double wide = 5 * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(t), z > 0 ? 2 : 6)));
            int keel = (int) Math.round(8 + 3 * t * t);
            int rail = 14 + (z > 8 ? (z - 8) / 2 : 0);
            for (int y = keel; y <= rail; y++) {
                int x = (int) Math.round(wide * Math.min(1, 0.35 + (y - keel) * 0.2));
                w.put(-x, y, z, hull);
                w.put(x, y, z, hull);
                if (y == keel || y == 13) {
                    w.box(-x, y, z, x, y, z, y == 13 ? "purpur_block*3|stripped_pale_oak_wood" : hull);
                }
            }
        }
        w.walls(-4, 14, -12, 4, 18, -6, "purpur_block*4|end_stone_bricks"); // the cabin
        w.box(-5, 19, -13, 5, 19, -5, "purpur_slab[type=bottom]");
        w.box(-4, 19, -12, 4, 19, -6, "purpur_block");
        w.air(-3, 14, -11, 3, 18, -7);
        w.air(0, 14, -6, 0, 15, -6);
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 4, 16, -9, "magenta_stained_glass");
            w.put(s * 2, 16, -6, "magenta_stained_glass");
            w.put(s * 2, 16, -12, "magenta_stained_glass");
        }
        w.put(0, 18, -9, "sea_lantern");
        if (w.site.winged()) {
            w.gift(0, 14, -11, "south", Material.ELYTRA);
        }
        w.loot(-3, 14, -9, "east", LootTables.END_CITY_TREASURE);
        w.put(3, 14, -10, "brewing_stand");
        w.box(0, 14, 1, 0, 30, 1, "purpur_pillar"); // mast and sails
        w.box(-5, 27, 1, 5, 27, 1, "end_stone_brick_wall");
        for (int y = 18; y <= 26; y++) {
            int half = y > 24 ? 4 : 5;
            for (int x = -half; x <= half; x++) {
                int belly = Math.abs(x) < 4 && y > 18 && y < 26 ? 3 : 2;
                w.put(x, y, belly, (x + y & 3) == 0 ? "magenta_wool" : "purple_wool");
            }
        }
        for (int i = 0; i < 4; i++) {
            w.put(0, 18 + i / 2, 15 + i, "end_rod[facing=south]");
        }
        // The anchor, which is also the way up.
        for (int y = 14; y > -8; y--) {
            w.air(3, y, 5, 3, y, 5);
            w.put(3, y, 6, "purpur_pillar");
            w.put(3, y, 5, "ladder[facing=north]");
        }
        w.air(3, 14, 5, 3, 15, 4);
        w.disc(3, 0, 5, 3, "end_stone");
        w.foot(3, -1, 5, "end_stone");
        w.put(3, 1, 5, "ladder[facing=north]");
        w.creature(-2, 15, 5, EntityType.SHULKER);
        w.creature(2, 15, 9, EntityType.SHULKER);
        w.creature(2, 15, -8, EntityType.SHULKER);
    }
}
