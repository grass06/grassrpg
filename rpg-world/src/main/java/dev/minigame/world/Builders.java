package dev.minigame.world;

import org.bukkit.loot.LootTables;

import java.util.Random;

/**
 * Puts up every building there is; see {@link Sites.Kind} for which stands where. All are drawn with
 * their floor's top block at height 0 and their front towards +z ("south"), and turned by {@link Works}.
 */
final class Builders {

    private Builders() {
    }

    static void build(Sites.Kind kind, Works w) {
        switch (kind) {
            case WINDMILL -> windmill(w);
            case PAGODA -> pagoda(w);
            case CRYPT -> crypt(w);
            case OLD_KEEP -> keep(w);
            case ELVEN_TREE -> elvenTree(w);
            case ELVEN_COURT -> elvenCourt(w);
            case SAND_TOMB -> tomb(w, 15, false);
            case PHARAOH_TOMB -> tomb(w, 19, true);
            case OASIS -> oasis(w);
            case WITCH_HUTS -> witchHuts(w);
            case SUN_TEMPLE -> sunTemple(w);
            case WIND_SHRINE -> windShrine(w);
            case FROST_HALL -> frostHall(w);
            case EMBER_KEEP -> emberKeep(w);
            case EMBER_THRONE -> emberThrone(w);
            case HOLLOW_CHAPEL -> chapel(w);
            case OUTLAW_TOWN -> outlawTown(w);
            case STAR_GATE -> starGate(w);
            case WRECK -> wreck(w);
            case INFERNAL_KEEP -> FarBuilders.infernalKeep(w);
            case GILDED_HALL -> FarBuilders.gildedHall(w);
            case SOUL_BONES -> FarBuilders.bones(w);
            case PURPUR_SPIRE -> FarBuilders.purpurSpire(w);
            case VOID_SHIP -> FarBuilders.voidShip(w);
        }
        w.finish();
    }

    // ------------------------------------------------------------------ gentle country

    private static void windmill(Works w) {
        String wall = "white_terracotta*3|calcite";
        String stone = "cobblestone*3|stone_bricks|andesite";
        for (int x = -11; x <= 11; x++) { // a field of wheat around it, as far as the ground goes along
            for (int z = -11; z <= 11; z++) {
                int y = w.ground(x, z, 3);
                if (Math.hypot(x, z) > 11 || Math.hypot(x, z) < 7 || Math.abs(y) > 2 || Math.abs(x) <= 1 && z > 0) {
                    continue;
                }
                w.put(x, y, z, "farmland[moisture=7]");
                w.put(x, y + 1, z, "wheat[age=7]*4|wheat[age=5]|wheat[age=3]");
            }
        }
        w.roundPad(6, 22, "coarse_dirt|dirt_path*3|grass_block", "dirt");
        for (int y = 0; y <= 15; y++) {
            double r = 4.4 - y * 0.09;
            w.ring(0, y, 0, r - 1.1, r, y <= 3 ? stone : wall);
            if (y % 5 == 0) {
                w.disc(0, y, 0, r - 1, "spruce_planks");
            }
        }
        for (int a = 0; a < 4; a++) {
            for (int y = 4; y <= 15; y++) {
                int[] c = {a == 0 || a == 3 ? -3 : 3, a < 2 ? -3 : 3};
                if (Math.hypot(c[0], c[1]) <= 4.4 - y * 0.09 + 0.3) {
                    w.put(c[0], y, c[1], "stripped_spruce_log");
                }
            }
        }
        for (int i = 0; i <= 4; i++) { // the cap
            w.disc(0, 16 + i, 0, 4.2 - i * 0.95, "dark_oak_planks*4|spruce_planks");
        }
        w.air(0, 1, 2, 0, 2, 4);
        w.put(0, 1, 4, "spruce_door[facing=north,half=lower]");
        w.put(0, 2, 4, "spruce_door[facing=north,half=upper]");
        for (int y = 1; y <= 10; y++) {
            w.put(-2, y, 0, "ladder[facing=east]");
            w.put(-3, y, 0, "stripped_spruce_log");
        }
        for (int y : new int[] {7, 12}) {
            w.put(3, y, 0, "glass");
            w.put(0, y, -3, "glass");
        }
        // Sails, on an axle high up at the front.
        w.box(0, 14, 2, 0, 14, 5, "stripped_dark_oak_log[axis=z]");
        for (int s = 1; s <= 8; s++) {
            for (int[] d : new int[][] {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
                int x = d[0] * s;
                int y = 14 + d[1] * s;
                w.put(x, y, 5, "dark_oak_planks");
                if (s > 2) {
                    w.put(x - d[1] * d[0] * d[0], y, 5, "white_wool");
                    w.put(x, y - d[0] * d[1], 5, "white_wool");
                }
            }
        }
        w.put(1, 1, -1, "hay_block");
        w.put(2, 1, -1, "hay_block[axis=x]");
        w.put(1, 2, -1, "hay_block");
        w.loot(-1, 6, -2, "south", LootTables.VILLAGE_PLAINS_HOUSE);
        w.put(1, 6, -2, "crafting_table");
        w.put(0, 4, 0, "lantern[hanging=true]");
        w.put(0, 9, 0, "lantern[hanging=true]");
        w.put(2, 1, 5, "barrel[facing=up]");
        w.put(3, 1, 4, "composter");
    }

    private static void pagoda(Works w) {
        w.roundPad(12.4, 22, "gravel*2|moss_block*3|grass_block*4|podzol", "dirt");
        for (int z = 6; z <= 12; z++) {
            for (int x = -1; x <= 1; x++) {
                w.put(x, 0, z, "stone_bricks*2|polished_andesite");
            }
        }
        w.box(-7, 0, -7, 7, 0, 7, "stone_bricks*3|polished_andesite");
        w.box(-6, 1, -6, 6, 1, 6, "stone_bricks");
        w.box(-1, 1, 7, 1, 1, 7, "stone_brick_stairs[facing=north]");
        int floor = 1;
        for (int t = 0; t < 3; t++) {
            int h = 5 - t;
            w.box(-h, floor, -h, h, floor, h, "cherry_planks");
            w.walls(-h, floor + 1, -h, h, floor + 3, h, "cherry_planks*3|stripped_cherry_wood");
            for (int c = -1; c <= 1; c += 2) {
                for (int d = -1; d <= 1; d += 2) {
                    w.box(c * h, floor + 1, d * h, c * h, floor + 4, d * h, "red_concrete");
                }
            }
            for (int i = -h + 2; i <= h - 2; i++) {
                for (int s = -1; s <= 1; s += 2) {
                    w.put(i, floor + 2, s * h, "white_stained_glass_pane");
                    w.put(s * h, floor + 2, i, "white_stained_glass_pane");
                }
            }
            w.air(-1, floor + 1, h, 1, floor + 3, h);
            // A roof that reaches out over the wall and turns up at the corners.
            int e = h + 2;
            for (int i = 0; i < 3; i++) {
                int r = e - i;
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) == r) {
                            w.put(x, floor + 4 + i / 2, z, (i & 1) == 0 ? "dark_prismarine_slab[type=bottom]" : "dark_prismarine_slab[type=top]");
                        }
                    }
                }
            }
            for (int c = -1; c <= 1; c += 2) {
                for (int d = -1; d <= 1; d += 2) {
                    w.put(c * e, floor + 4, d * e, "dark_prismarine");
                    w.put(c * e, floor + 5, d * e, "dark_prismarine_slab");
                    w.put(c * e, floor + 3, d * e, "lantern[hanging=true]");
                }
            }
            w.box(-h + 1, floor + 5, -h + 1, h - 1, floor + 5, h - 1, "dark_prismarine");
            w.box(-h + 1, floor + 4, -h + 1, h - 1, floor + 4, h - 1, "cherry_planks");
            floor += 5;
        }
        w.box(-1, floor + 1, -1, 1, floor + 1, 1, "dark_prismarine");
        w.box(0, floor + 2, 0, 0, floor + 3, 0, "gold_block");
        w.put(0, floor + 4, 0, "lightning_rod");
        for (int y = 2; y <= 11; y++) { // up through all three
            w.put(-2, y, -2, "ladder[facing=east]");
            w.put(-3, y, -2, "cherry_planks");
        }
        w.put(0, 1, -3, "gold_block");
        w.put(0, 2, -3, "decorated_pot");
        w.put(-1, 2, -3, "candle[candles=3,lit=true]");
        w.put(1, 2, -3, "candle[candles=3,lit=true]");
        w.loot(0, 12, -1, "south", LootTables.VILLAGE_TEMPLE);
        w.loot(2, 7, -2, "south", LootTables.VILLAGE_TOOLSMITH);
        // A gate on the path.
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 3, 1, 11, s * 3, 5, 11, "red_concrete");
            w.foot(s * 3, 0, 11, "stone_bricks");
            w.put(s * 5, 6, 11, "red_concrete");
        }
        w.box(-4, 4, 11, 4, 4, 11, "red_concrete");
        w.box(-4, 6, 11, 4, 6, 11, "red_concrete");
        w.box(-5, 7, 11, 5, 7, 11, "blackstone_slab");
    }

    private static void crypt(Works w) {
        String brick = "stone_bricks*4|mossy_stone_bricks*2|cracked_stone_bricks*2";
        w.pad(-5, -5, 5, 6, 9, brick, "cobblestone");
        w.walls(-4, 1, -4, 4, 4, 4, brick);
        for (int i = 0; i <= 4; i++) { // a steep roof
            w.box(-5 + i, 5 + i, -5, 5 - i, 5 + i, 5, i == 4 ? "stone_bricks" : "deepslate_tiles*4|cracked_deepslate_tiles");
            if (i < 4) {
                w.air(-4 + i, 5 + i, -4, 4 - i, 5 + i, 4);
                w.box(-4 + i, 5 + i, 4, 4 - i, 5 + i, 4, brick);
                w.box(-4 + i, 5 + i, -4, 4 - i, 5 + i, -4, brick);
            }
        }
        w.air(-1, 1, 4, 1, 3, 4);
        w.put(-1, 3, 4, "stone_brick_stairs[facing=west,half=top]");
        w.put(1, 3, 4, "stone_brick_stairs[facing=east,half=top]");
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 3, 1, 5, "stone_brick_wall");
            w.put(s * 3, 2, 5, "soul_lantern");
            w.box(s * 4, 1, 0, s * 4, 3, 0, "iron_bars");
        }
        w.approach(1, 6, "coarse_dirt|gravel");
        // The vaults lie under the back: a passage with a chamber on each side and a greater one at its end.
        room(w, -2, -10, -16, 2, -5, -7, brick);
        for (int s = -1; s <= 1; s += 2) {
            room(w, s * 2, -10, -15, s * 11, -5, -8, brick);
            w.air(s * 2, -9, -12, s * 2, -7, -10);
            tombstone(w, s * 5, -9, -13);
            tombstone(w, s * 8, -9, -13);
            w.put(s * 10, -9, -9, "soul_torch");
            w.put(s * 3, -6, -9, "cobweb");
            w.loot(s * 10, -9, -12, s < 0 ? "east" : "west", LootTables.SIMPLE_DUNGEON);
        }
        room(w, -6, -10, -23, 6, -4, -15, brick);
        w.air(-1, -9, -16, 1, -7, -15);
        tombstone(w, -3, -9, -19);
        tombstone(w, 3, -9, -19);
        w.box(-2, -9, -22, 2, -9, -21, "polished_deepslate");
        w.loot(0, -8, -22, "south", LootTables.STRONGHOLD_CORRIDOR);
        w.put(-2, -8, -22, "candle[candles=4,lit=true]");
        w.put(2, -8, -22, "candle[candles=2,lit=true]");
        w.put(-5, -5, -22, "cobweb");
        w.put(0, -5, -18, "soul_lantern[hanging=true]");
        w.put(0, -6, -11, "soul_lantern[hanging=true]");
        for (int i = 0; i <= 9; i++) { // and the stair down to it
            int z = 2 - i;
            w.box(-2, -i - 1, z, 2, Math.min(0, 3 - i), z, brick);
        }
        for (int i = 0; i <= 9; i++) {
            int z = 2 - i;
            w.air(-1, -i, z, 1, Math.min(3, 3 - i), z);
            w.box(-1, -i, z, 1, -i, z, "stone_brick_stairs[facing=south]");
        }
    }

    /** A walled, floored and roofed space dug out of the rock; the numbers are its outside. */
    private static void room(Works w, int x1, int y1, int z1, int x2, int y2, int z2, String wall) {
        int a = Math.min(x1, x2);
        int b = Math.max(x1, x2);
        for (int x = a; x <= b; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = y1; y <= y2; y++) {
                    boolean shell = x == a || x == b || z == z1 || z == z2 || y == y1 || y == y2;
                    if (shell && !w.type(x, y, z).isAir() || shell && y == y1) {
                        w.put(x, y, z, wall);
                    } else if (!shell) {
                        w.put(x, y, z, "air");
                    }
                }
            }
        }
    }

    private static void tombstone(Works w, int x, int y, int z) {
        w.box(x, y, z, x, y, z + 2, "polished_deepslate");
        w.box(x, y + 1, z, x, y + 1, z + 2, "deepslate_tile_slab");
        w.put(x, y + 1, z - 1, "chiseled_deepslate");
        w.put(x, y, z - 1, "chiseled_deepslate");
    }

    private static void keep(Works w) {
        String stone = "stone_bricks*4|cracked_stone_bricks*2|mossy_stone_bricks|cobblestone";
        w.roundPad(13, 20, "coarse_dirt*2|gravel|grass_block*3|dirt_path", "cobblestone|dirt");
        for (int i = 0; i < 360; i += 3) { // what's left of the outer wall
            double a = Math.toRadians(i);
            int x = (int) Math.round(Math.cos(a) * 12);
            int z = (int) Math.round(Math.sin(a) * 12);
            int high = (int) (3.2 + 2.2 * Math.sin(a * 3 + 1) + 1.2 * Math.sin(a * 7));
            if (Math.abs(x) <= 2 && z > 0) {
                continue;
            }
            w.box(x, 1, z, x, Math.max(1, high), z, stone);
            w.foot(x, 0, z, "cobblestone");
        }
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 3, 1, 12, s * 3, 6, 12, stone);
            w.put(s * 3, 7, 12, "lantern");
        }
        // The tower: three floors and a roof to stand on.
        w.box(-5, 0, -5, 5, 0, 5, stone);
        w.walls(-5, 1, -5, 5, 17, 5, stone);
        for (int y : new int[] {6, 12, 17}) {
            w.box(-4, y, -4, 4, y, 4, "spruce_planks*5|oak_planks");
            w.box(-4, y, 0, 4, y, 0, "spruce_log[axis=x]");
        }
        for (int i = -6; i <= 6; i++) {
            for (int s = -1; s <= 1; s += 2) {
                w.put(i, 16, s * 6, "stone_brick_stairs[facing=" + (s < 0 ? "south" : "north") + ",half=top]");
                w.put(s * 6, 16, i, "stone_brick_stairs[facing=" + (s < 0 ? "east" : "west") + ",half=top]");
                w.put(i, 17, s * 6, stone);
                w.put(s * 6, 17, i, stone);
                if ((i & 1) == 0) {
                    w.put(i, 18, s * 6, "stone_bricks");
                    w.put(s * 6, 18, i, "stone_bricks");
                }
            }
        }
        for (int y : new int[] {3, 8, 14}) {
            for (int s = -1; s <= 1; s += 2) {
                w.box(s * 5, y, 0, s * 5, y + 1, 0, "iron_bars");
                w.box(s * 2, y, -5, s * 2, y + 1, -5, "iron_bars");
            }
        }
        w.air(-1, 1, 5, 1, 3, 5);
        w.put(-1, 3, 5, "stone_brick_stairs[facing=west,half=top]");
        w.put(1, 3, 5, "stone_brick_stairs[facing=east,half=top]");
        for (int y = 1; y <= 17; y++) {
            w.put(4, y, -4, "ladder[facing=west]");
        }
        w.approach(1, 13, "coarse_dirt|gravel");
        w.treasure("south");
        w.put(-3, 7, 0, "barrel[facing=up]");
        w.put(-3, 8, 0, "barrel[facing=up]");
        w.loot(-3, 13, 2, "east", LootTables.PILLAGER_OUTPOST);
        w.put(0, 1, 0, "campfire");
        w.put(-3, 1, -3, "hay_block");
        w.put(-2, 1, -3, "hay_block[axis=x]");
        w.put(0, 11, 1, "lantern[hanging=true]");
        w.put(0, 16, 1, "lantern[hanging=true]");
        w.box(-5, 18, -5, -5, 23, -5, "spruce_fence");
        w.box(-4, 21, -5, -2, 22, -5, "red_wool");
        w.put(-4, 23, -5, "red_wool");
    }

    // ------------------------------------------------------------------ Elderwood

    private static void elvenTree(Works w) {
        String wood = "dark_oak_wood";
        String floor = "birch_planks*4|stripped_birch_wood";
        String leaves = "dark_oak_leaves[persistent=true]*5|flowering_azalea_leaves[persistent=true]";
        w.roundPad(8, 9, "moss_block*4|podzol*2|grass_block*2|rooted_dirt", "dirt");
        for (int y = -3; y <= 31; y++) {
            w.disc(0, y, 0, 3.6 - y * 0.06 + (y < 4 ? (4 - y) * 0.4 : 0), wood);
        }
        tuft(w, 0, 32, 0, 9, leaves);
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7 + 0.3;
            int from = 20 + i * 5 % 9;
            for (double t = 1; t <= 10; t += 0.5) {
                w.put((int) Math.round(Math.cos(a) * t), (int) Math.round(from + t * 0.5), (int) Math.round(Math.sin(a) * t), wood);
            }
            tuft(w, (int) Math.round(Math.cos(a) * 11), from + 6, (int) Math.round(Math.sin(a) * 11), 6, leaves);
        }
        // A walk around the trunk, and three houses out on the boughs.
        w.ring(0, 10, 0, 2.5, 6.4, floor);
        w.ring(0, 11, 0, 5.6, 6.4, "birch_fence");
        double[] turns = {Math.PI / 2, Math.PI * 11 / 12, Math.PI * 4 / 3}; // clear of where the steps come up
        for (int i = 0; i < 3; i++) {
            double a = turns[i];
            double cx = Math.cos(a) * 12;
            double cz = Math.sin(a) * 12;
            for (double t = 3; t <= 12; t += 0.4) { // the bough under it, and the way over
                int bx = (int) Math.round(Math.cos(a) * t);
                int bz = (int) Math.round(Math.sin(a) * t);
                w.put(bx, 9 - (int) Math.max(0, 3 - t / 3), bz, wood);
                for (double s = -1; s <= 1; s += 0.5) {
                    int px = (int) Math.round(Math.cos(a) * t - Math.sin(a) * s);
                    int pz = (int) Math.round(Math.sin(a) * t + Math.cos(a) * s);
                    if (t > 5) {
                        w.put(px, 10, pz, floor);
                        w.air(px, 11, pz, px, 13, pz);
                    }
                }
            }
            w.disc(cx, 10, cz, 4.2, floor);
            w.ring(cx, 11, cz, 3.4, 4.2, "birch_fence");
            for (int k = 0; k < 6; k++) {
                double b = a + (k + 0.5) * Math.PI / 3;
                w.box((int) Math.round(cx + Math.cos(b) * 3.6), 11, (int) Math.round(cz + Math.sin(b) * 3.6),
                        (int) Math.round(cx + Math.cos(b) * 3.6), 13, (int) Math.round(cz + Math.sin(b) * 3.6), "stripped_birch_log");
            }
            for (double s = -1; s <= 1; s += 0.5) { // the way in
                for (double t = 4.8; t <= 9.4; t += 0.4) {
                    int px = (int) Math.round(Math.cos(a) * t - Math.sin(a) * s);
                    int pz = (int) Math.round(Math.sin(a) * t + Math.cos(a) * s);
                    w.air(px, 11, pz, px, 13, pz);
                }
            }
            for (int k = 0; k < 5; k++) {
                w.disc(cx, 14 + k, cz, 5 - k * 1.1, k == 0 ? "weathered_cut_copper*3|oxidized_cut_copper" : "oxidized_cut_copper*3|weathered_cut_copper");
            }
            w.put((int) Math.round(cx), 13, (int) Math.round(cz), "lantern[hanging=true]");
        }
        // Steps winding up the trunk: half a block each, with room to walk kept above them.
        double[][] steps = new double[21][];
        for (int i = 0; i <= 20; i++) {
            steps[i] = new double[] {Math.PI / 2 - 1.1 - (20 - i) * 0.21, i / 2.0};
        }
        for (double[] s : steps) {
            for (double r = 4; r <= 5.6; r += 0.4) {
                int x = (int) Math.round(Math.cos(s[0]) * r);
                int z = (int) Math.round(Math.sin(s[0]) * r);
                w.air(x, (int) s[1] + 1, z, x, (int) s[1] + 4, z);
            }
        }
        for (double[] s : steps) {
            for (double r = 4; r <= 5.6; r += 0.4) {
                int x = (int) Math.round(Math.cos(s[0]) * r);
                int z = (int) Math.round(Math.sin(s[0]) * r);
                w.put(x, (int) Math.ceil(s[1]), z, s[1] == (int) s[1] ? "birch_slab[type=top]" : "birch_slab[type=bottom]");
            }
        }
        w.treasure("north");
        w.put(-12, 11, 3, "enchanting_table");
        w.put(-14, 11, 3, "bookshelf");
        w.put(-14, 11, 4, "bookshelf");
        w.loot(-6, 11, -12, "south", LootTables.STRONGHOLD_LIBRARY);
        for (int i = 0; i < 10; i++) { // lights around its foot
            double a = i * Math.PI / 5;
            int x = (int) Math.round(Math.cos(a) * 11);
            int z = (int) Math.round(Math.sin(a) * 11);
            int y = w.ground(x, z, 8);
            if (i % 2 == 0) {
                w.put(x, y + 1, z, "birch_fence");
                w.put(x, y + 2, z, "birch_fence");
                w.put(x, y + 3, z, "lantern");
            } else {
                w.fill(x, y + 1, z, "flowering_azalea|azalea");
            }
        }
    }

    private static void tuft(Works w, int x, int y, int z, int r, String leaves) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= r / 2 + 1; dy++) {
                    double d = (dx * dx + dz * dz) / (double) (r * r) + dy * dy / (dy < 0 ? 5.0 : r * r * 0.4);
                    if (d <= 0.8 || d <= 1.05 && w.rng.nextInt(3) > 0) {
                        w.fill(x + dx, y + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    private static void elvenCourt(Works w) {
        w.roundPad(17.4, 18, "moss_block*5|grass_block*2|podzol", "dirt");
        w.ring(0, 0, 0, 9.5, 11, "calcite*3|polished_diorite");
        w.disc(0, 0, 0, 5.5, "calcite*3|polished_diorite");
        w.disc(0, 0, 0, 2.2, "verdant_froglight");
        w.box(-1, 0, 5, 1, 0, 17, "calcite*3|polished_diorite|moss_block");
        for (int i = 0; i < 12; i++) { // living pillars, branches meeting overhead
            double a = (i + 0.5) * Math.PI / 6;
            for (int y = 0; y <= 15; y++) {
                double r = 14 - 9 * Math.pow(y / 15.0, 3);
                int x = (int) Math.round(Math.cos(a) * r);
                int z = (int) Math.round(Math.sin(a) * r);
                w.box(x, y, z, x, y + 1, z, "birch_wood*3|stripped_birch_wood");
                if (y < 3) {
                    w.disc(Math.cos(a) * r, y, Math.sin(a) * r, 1.5 - y * 0.3, "birch_wood");
                    w.foot(x, y - 1, z, "birch_wood");
                }
            }
            tuft(w, (int) Math.round(Math.cos(a) * 12), 12, (int) Math.round(Math.sin(a) * 12), 3, "birch_leaves[persistent=true]*3|flowering_azalea_leaves[persistent=true]");
            double b = i * Math.PI / 6; // lights hung between them
            if (i != 3) {
                int x = (int) Math.round(Math.cos(b) * 14);
                int z = (int) Math.round(Math.sin(b) * 14);
                w.put(x, 1, z, "flowering_azalea");
                w.foot(x, 0, z, "moss_block");
            }
        }
        w.ring(0, 15, 0, 4, 6, "birch_leaves[persistent=true]*2|flowering_azalea_leaves[persistent=true]");
        w.ring(0, 16, 0, 2.6, 5, "birch_leaves[persistent=true]|flowering_azalea_leaves[persistent=true]");
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 5);
            int z = (int) Math.round(Math.sin(a) * 5);
            int low = 10 + i % 3;
            w.box(x, low + 1, z, x, 14, z, "iron_chain");
            w.put(x, low, z, "lantern[hanging=true]");
        }
        // The throne, up three steps at the back.
        for (int i = 0; i < 3; i++) {
            w.box(-5 + i, i, -15 + i, 5 - i, i, -9 - i, "calcite*3|polished_diorite");
            w.box(-3 + i, i, -8 - i, 3 - i, i, -8 - i, "quartz_stairs[facing=north]");
        }
        w.treasure("south");
        w.box(-1, 3, -14, 1, 6, -14, "stripped_birch_wood");
        w.put(0, 3, -13, "quartz_stairs[facing=north]");
        w.box(-2, 3, -14, -2, 8, -14, "birch_wood");
        w.box(2, 3, -14, 2, 8, -14, "birch_wood");
        w.put(0, 7, -14, "verdant_froglight");
        w.put(-2, 9, -14, "flowering_azalea_leaves[persistent=true]");
        w.put(2, 9, -14, "flowering_azalea_leaves[persistent=true]");
        w.loot(-4, 1, -13, "east", LootTables.STRONGHOLD_LIBRARY);
    }

    // ------------------------------------------------------------------ Dunes

    private static void tomb(Works w, int half, boolean royal) {
        String skin = "smooth_sandstone*4|cut_sandstone*2|sandstone";
        int room = royal ? 9 : 6;
        int roof = royal ? 9 : 6;
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                int high = half - Math.max(Math.abs(x), Math.abs(z));
                w.air(x, high + 1, z, x, high + 7, z);
                for (int y = 0; y <= high; y++) {
                    boolean outside = y >= high - 1;
                    w.put(x, y, z, outside ? royal && high == half ? "gold_block" : royal && high >= half - 3 ? "gold_block|cut_sandstone" : skin
                            : "cut_sandstone*3|smooth_sandstone");
                }
                w.foot(x, -1, z, "sandstone");
            }
        }
        // The burial chamber, and the passage to it.
        w.air(-room, 1, -room, room, roof, room);
        w.air(-1, 1, room, 1, 4, half + 1);
        w.box(-room, 0, -room, room, 0, room, "orange_terracotta|cut_sandstone*3|smooth_sandstone*2");
        w.box(-1, 0, room, 1, 0, half + 1, "blue_terracotta|cut_sandstone*4");
        w.walls(-3, 1, half - 3, 3, 6, half + 1, "cut_sandstone");
        w.box(-3, 7, half - 3, 3, 7, half + 1, "smooth_sandstone_slab");
        w.air(-1, 1, half - 3, 1, 4, half + 1);
        w.put(0, 6, half + 1, "chiseled_sandstone");
        w.walls(-room, roof - 1, -room, room, roof - 1, room, "blue_terracotta|orange_terracotta");
        for (int s = -1; s <= 1; s += 2) {
            for (int z = -room + 2; z <= room - 1; z += 3) {
                w.box(s * (room - 1), 1, z, s * (room - 1), roof - 1, z, "cut_sandstone");
                w.put(s * (room - 1), 3, z, "chiseled_sandstone");
                w.put(s * (room - 2), 3, z, "wall_torch[facing=" + (s < 0 ? "east" : "west") + "]");
            }
            // Needles of stone at either side of the door.
            int x = s * 6;
            w.box(x, 1, half, x, royal ? 12 : 8, half, "cut_sandstone*3|chiseled_sandstone");
            w.put(x, royal ? 13 : 9, half, "gold_block");
            w.foot(x, 0, half, "cut_sandstone");
        }
        if (royal) {
            w.box(-3, 1, -8, 3, 1, -5, "chiseled_sandstone|cut_sandstone*3");
            w.box(-1, 1, -4, 1, 1, -4, "sandstone_stairs[facing=north]");
            w.box(-1, 2, -8, 1, 2, -8, "gold_block");
            w.put(0, 3, -8, "gold_block");
            w.put(-3, 2, -8, "soul_lantern");
            w.put(3, 2, -8, "soul_lantern");
            w.put(0, roof - 1, 0, "glowstone");
            w.loot(-7, 1, 7, "east", LootTables.DESERT_PYRAMID);
            w.loot(7, 1, 7, "west", LootTables.DESERT_PYRAMID);
        } else {
            for (int s = -1; s <= 1; s += 2) {
                w.box(s * 3, 1, -5, s * 3, 1, -3, "smooth_sandstone");
                w.box(s * 3, 2, -5, s * 3, 2, -3, "smooth_sandstone_slab");
                w.put(s * 3, 1, -5, "chiseled_sandstone");
            }
            w.put(-1, 1, -5, "decorated_pot");
            w.put(1, 1, -5, "decorated_pot");
        }
        w.approach(1, half + 2, "sandstone");
        w.treasure("south");
        // A room under the floor that's easy to miss: one tile of the floor is loose.
        room(w, -4, -6, -4, 4, -2, 4, "cut_sandstone*3|sandstone");
        w.put(0, -1, 0, "air");
        w.put(0, 0, 0, "sandstone_slab[type=top]");
        w.put(0, -5, 0, "water");
        w.loot(-3, -5, 0, "east", LootTables.DESERT_PYRAMID);
        w.put(3, -5, 0, "soul_torch");
    }

    private static void oasis(Works w) {
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                double d = Math.hypot(x, z);
                if (d <= 16.4) {
                    w.air(x, 1, z, x, 12, z);
                    w.put(x, 0, z, d < 8.6 + w.rng.nextInt(2) ? "grass_block*4|moss_block" : "sand");
                    w.put(x, -1, z, "sandstone");
                    w.foot(x, -2, z, "sandstone");
                }
            }
        }
        w.disc(0, 0, 0, 5.3, "water");
        w.disc(0, -1, 0, 5.3, "sand");
        w.disc(0, -2, 0, 6.3, "sandstone");
        w.disc(0, -1, 0, 3.4, "water");
        for (int i = 0; i < 26; i++) {
            double a = w.rng.nextDouble() * Math.PI * 2;
            double r = 6.2 + w.rng.nextDouble() * 2;
            w.fill((int) Math.round(Math.cos(a) * r), 1, (int) Math.round(Math.sin(a) * r), "short_grass*3|fern|blue_orchid");
        }
        int[][] palms = {{6, -5}, {-7, -3}, {-4, 7}, {7, 5}};
        for (int[] p : palms) {
            int lean = p[0] > 0 ? 1 : -1;
            int high = 6 + w.rng.nextInt(3);
            for (int y = 0; y <= high; y++) {
                w.put(p[0] + (y > 2 ? lean : 0) + (y > 5 ? lean : 0), y, p[1], "stripped_jungle_wood");
            }
            int tx = p[0] + lean * 2;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                for (int s = 0; s <= (d[0] != 0 && d[1] != 0 ? 2 : 3); s++) {
                    w.put(tx + d[0] * s, high + 1 - (s > 2 ? 1 : 0), p[1] + d[1] * s, "jungle_leaves[persistent=true]");
                }
            }
        }
        tent(w, 0, -13, true, "red_wool", "orange_wool");
        tent(w, -13, 3, false, "orange_wool", "white_wool");
        tent(w, 13, 1, false, "purple_wool", "white_wool");
        tent(w, 9, -11, true, "white_wool", "red_wool");
        tent(w, -9, -11, true, "cyan_wool", "white_wool");
        w.treasure("south");
        w.put(0, 1, 11, "campfire");
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 2, 1, 11, "stripped_acacia_log[axis=x]");
        }
        w.put(-12, 1, 3, "barrel[facing=up]");
        w.put(12, 1, 1, "red_bed[part=foot,facing=east]");
        w.put(13, 1, 1, "red_bed[part=head,facing=east]");
        w.loot(9, 1, -12, "south", LootTables.VILLAGE_DESERT_HOUSE);
        w.put(-9, 1, -12, "hay_block");
    }

    /** A tent five blocks long, open at both ends; {@code along} lets the ends face front and back. */
    private static void tent(Works w, int x, int z, boolean along, String cloth, String stripe) {
        for (int i = -2; i <= 2; i++) {
            String c = (i & 1) == 0 ? cloth : stripe;
            for (int s = 0; s <= 3; s++) {
                for (int side = -1; side <= 1; side += 2) {
                    int across = side * (3 - s);
                    w.put(x + (along ? across : i), 1 + s, z + (along ? i : across), c);
                }
            }
        }
        for (int i = -1; i <= 1; i++) {
            for (int s = -1; s <= 1; s++) {
                w.put(x + (along ? s : i), 0, z + (along ? i : s), "red_terracotta|orange_terracotta");
            }
        }
        w.put(x, 3, z, "lantern[hanging=true]");
    }

    // ------------------------------------------------------------------ Mistfen

    private static void witchHuts(Works w) {
        w.roundPad(7, 12, "mud*3|moss_block|podzol|coarse_dirt", "mud|packed_mud");
        hut(w, 0, -9, "south", true);
        hut(w, -9, 4, "east", false);
        hut(w, 9, 4, "west", false);
        // Stairs up to each from the middle.
        for (int i = 0; i < 4; i++) {
            w.box(-1, i + 1, -2 - i, 1, i + 1, -2 - i, "spruce_stairs[facing=north]");
            w.put(-2 - i, i + 1, 4, "spruce_stairs[facing=west]");
            w.put(2 + i, i + 1, 4, "spruce_stairs[facing=east]");
        }
        w.put(0, 1, 1, "campfire");
        w.put(0, 2, 1, "water_cauldron[level=3]");
        w.put(3, 1, 0, "brown_mushroom");
        w.put(-3, 1, 0, "red_mushroom");
        w.put(3, 1, 6, "jack_o_lantern[facing=south]");
        w.put(-3, 1, 6, "jack_o_lantern[facing=south]");
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 5, 1, -2, "spruce_fence");
            w.put(s * 5, 2, -2, "skeleton_skull");
        }
        w.treasure("south");
        w.put(1, 5, -11, "brewing_stand");
        w.put(-1, 5, -11, "cauldron");
        w.loot(-11, 5, 4, "east", LootTables.VILLAGE_TEMPLE);
        w.put(-10, 5, 2, "bookshelf");
        w.put(11, 5, 4, "potted_red_mushroom");
        w.put(11, 5, 5, "crafting_table");
    }

    private static void hut(Works w, int x, int z, String door, boolean tall) {
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                w.air(x + dx, 1, z + dz, x + dx, 8, z + dz);
                w.foot(x + dx, 3, z + dz, "mangrove_log");
                w.box(x + dx, 4, z + dz, x + dx, 8, z + dz, "mangrove_log");
            }
        }
        w.air(x - 3, 5, z - 3, x + 3, 12, z + 3);
        w.box(x - 3, 4, z - 3, x + 3, 4, z + 3, "spruce_slab[type=top]");
        w.box(x - 2, 4, z - 2, x + 2, 4, z + 2, "spruce_planks*3|mangrove_planks");
        w.walls(x - 2, 5, z - 2, x + 2, 7, z + 2, "spruce_planks*4|dark_oak_planks");
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                w.box(x + dx, 5, z + dz, x + dx, 7, z + dz, "mangrove_log");
            }
        }
        w.put(x, 6, z - 2, "brown_stained_glass_pane");
        w.put(x, 6, z + 2, "brown_stained_glass_pane");
        w.put(x - 2, 6, z, "brown_stained_glass_pane");
        w.put(x + 2, 6, z, "brown_stained_glass_pane");
        switch (door) {
            case "south" -> w.air(x, 5, z + 2, x, 6, z + 2);
            case "east" -> w.air(x + 2, 5, z, x + 2, 6, z);
            default -> w.air(x - 2, 5, z, x - 2, 6, z);
        }
        int high = tall ? 6 : 4;
        for (int i = 0; i < high; i++) { // a crooked pointed roof
            double r = 3.6 * (1 - i / (double) high);
            int lean = i > 2 ? 1 : 0;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (Math.abs(dx) <= r && Math.abs(dz) <= r) {
                        w.put(x + dx + lean, 8 + i, z + dz, "dark_oak_planks*3|dark_oak_wood|moss_block");
                    }
                }
            }
        }
        w.put(x, 7, z, "soul_lantern[hanging=true]");
    }

    // ------------------------------------------------------------------ Jungle

    private static void sunTemple(Works w) {
        String stone = "mossy_stone_bricks*3|stone_bricks*2|mossy_cobblestone*2|cracked_stone_bricks";
        w.pad(-16, -16, 16, 16, 20, "moss_block*2|mossy_cobblestone|grass_block*3", "mossy_cobblestone|dirt");
        for (int t = 0; t < 4; t++) {
            int h = 14 - t * 3;
            w.box(-h, t * 3, -h, h, t * 3 + 3, h, stone);
            w.walls(-h, t * 3 + 3, -h, h, t * 3 + 3, h, "chiseled_stone_bricks|stone_bricks*2|moss_block");
            for (int i = 0; i < 12; i++) {
                int a = w.rng.nextInt(h * 2 + 1) - h;
                String side = w.rng.nextBoolean() ? "north" : "south";
                w.fill(a, t * 3 + 2, side.equals("south") ? -h - 1 : h + 1, "vine[" + side + "=true]");
            }
        }
        // The long stair. Each step up is one step in, so it starts well outside the lowest tier.
        for (int i = 0; i < 12; i++) {
            int z = 17 - i;
            w.box(-3, 0, z, 3, i, z, stone);
            w.air(-2, i + 1, z, 2, i + 5, z);
            w.box(-2, i + 1, z, 2, i + 1, z, "stone_brick_stairs[facing=north]|mossy_stone_brick_stairs[facing=north]");
            w.put(-3, i + 1, z, stone);
            w.put(3, i + 1, z, stone);
        }
        w.air(-2, 13, 5, 2, 15, 5);
        for (int x = -4; x <= 4; x += 8) { // the house of the sun on top
            for (int z = -4; z <= 4; z += 4) {
                w.box(x, 13, z, x, 16, z, "chiseled_stone_bricks|mossy_stone_bricks*2");
            }
        }
        w.box(-5, 17, -5, 5, 17, 5, stone);
        w.box(-4, 18, -4, 4, 18, 4, "mossy_stone_brick_slab|stone_brick_slab");
        w.box(-2, 18, -5, 2, 22, -5, "stone_bricks|mossy_stone_bricks");
        for (int x = -3; x <= 3; x++) {
            for (int y = 18; y <= 24; y++) {
                double d = Math.hypot(x, y - 21);
                if (d <= 1.5) {
                    w.put(x, y, -5, "gold_block");
                } else if (d <= 3.1) {
                    w.put(x, y, -5, x == 0 || y == 21 || Math.abs(x) == Math.abs(y - 21) ? "gold_block" : "orange_terracotta");
                }
            }
        }
        w.box(-1, 13, -3, 1, 13, -3, "chiseled_stone_bricks");
        w.treasure("south");
        w.put(-1, 14, -3, "lantern");
        w.put(1, 14, -3, "lantern");
        w.put(0, 12, 0, "gold_block");
        w.approach(2, 18, "mossy_cobblestone|moss_block");
        // A way in at the back, low down, to a room few will look for.
        w.air(-5, 1, -5, 5, 4, 5);
        w.air(0, 1, -14, 0, 2, -5);
        w.put(0, 2, -14, "vine[south=true]");
        w.loot(-4, 1, 4, "east", LootTables.JUNGLE_TEMPLE);
        w.loot(4, 1, 4, "west", LootTables.JUNGLE_TEMPLE);
        w.box(-1, 1, 3, 1, 1, 4, "gold_block|chiseled_stone_bricks*3");
        w.put(0, 2, 4, "decorated_pot");
        w.put(-4, 1, -4, "torch");
        w.put(4, 1, -4, "torch");
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 5, 1, 15, s * 5, 4, 15, "chiseled_stone_bricks|mossy_stone_bricks");
            w.put(s * 5, 5, 15, "campfire");
        }
    }

    // ------------------------------------------------------------------ Skylands

    private static void windShrine(Works w) {
        w.roundPad(13.4, 20, "grass_block*4|moss_block|calcite", "dirt|stone");
        w.disc(0, 0, 0, 9.4, "calcite*3|polished_diorite|smooth_quartz");
        w.disc(0, 1, 0, 6.4, "smooth_quartz|calcite");
        w.ring(0, 1, 0, 5.6, 6.4, "smooth_quartz_slab");
        w.disc(0, 2, 0, 3.4, "smooth_quartz|calcite");
        w.ring(0, 2, 0, 2.6, 3.4, "smooth_quartz_slab");
        w.put(0, 3, 0, "chiseled_quartz_block");
        w.treasure("south");
        for (int i = 0; i < 8; i++) {
            double a = (i + 0.5) * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 11);
            int z = (int) Math.round(Math.sin(a) * 11);
            int high = w.rng.nextInt(3) == 0 ? 4 + w.rng.nextInt(4) : 12; // some have come down
            w.box(x - 1, 0, z - 1, x + 1, 1, z + 1, "chiseled_quartz_block|smooth_quartz*2");
            w.box(x, 2, z, x, high, z, "quartz_pillar");
            w.foot(x, -1, z, "calcite");
            if (high == 12) {
                w.box(x - 1, 13, z - 1, x + 1, 13, z + 1, "smooth_quartz");
                w.put(x, 14, z, "light_blue_stained_glass");
                w.put(x, 15, z, "sea_lantern");
                w.put(x, 16, z, "light_blue_stained_glass");
                for (double t = 1; t <= 4; t += 0.5) { // the start of an arch to the next one
                    int ax = (int) Math.round(x - Math.sin(a) * t);
                    int az = (int) Math.round(z + Math.cos(a) * t);
                    w.put(ax, 14 + (t > 2 ? 1 : 0), az, "smooth_quartz|calcite");
                }
            }
        }
        // A stone that never came down, turning over the middle.
        for (int y = -4; y <= 4; y++) {
            w.disc(0, 12 + y, 0, 2.8 - Math.abs(y) * 0.68, Math.abs(y) == 4 ? "amethyst_block" : "amethyst_block*3|light_blue_stained_glass|budding_amethyst");
        }
        w.put(0, 12, 0, "sea_lantern");
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            w.put((int) Math.round(Math.cos(a) * 5), 9 + i % 3 * 2, (int) Math.round(Math.sin(a) * 5), "amethyst_block|calcite");
        }
    }

    // ------------------------------------------------------------------ Frostspire

    private static void frostHall(Works w) {
        w.pad(-9, -14, 9, 14, 14, "snow_block*3|packed_ice|coarse_dirt", "stone|cobblestone");
        w.box(-6, 0, -13, 6, 0, 13, "spruce_planks*4|stripped_spruce_wood");
        w.walls(-6, 1, -13, 6, 4, 13, "spruce_planks*3|stripped_spruce_wood");
        w.walls(-6, 1, -13, 6, 1, 13, "cobblestone*2|stone_bricks");
        for (int z = -13; z <= 13; z += 5) {
            for (int s = -1; s <= 1; s += 2) {
                w.box(s * 6, 1, z == 12 ? 13 : z, s * 6, 4, z == 12 ? 13 : z, "spruce_log");
                if (z > -13 && z < 12) {
                    w.box(s * 3, 1, z, s * 3, 7, z, "stripped_spruce_log");
                }
            }
        }
        for (int i = 0; i <= 7; i++) { // a roof down to the ground, nearly, deep in snow
            for (int s = -1; s <= 1; s += 2) {
                int x = s * (7 - i);
                w.box(x, 4 + i, -14, x, 4 + i, 14, i == 7 ? "spruce_planks" : "dark_oak_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
                if (i < 7) {
                    w.box(x - s, 4 + i, -13, x - s, 4 + i, 13, "dark_oak_planks");
                }
            }
            if (i > 0 && i < 7) {
                w.box(-6 + i, 4 + i, -13, 6 - i, 4 + i, -13, "spruce_planks*3|stripped_spruce_wood");
                w.box(-6 + i, 4 + i, 13, 6 - i, 4 + i, 13, "spruce_planks*3|stripped_spruce_wood");
            }
        }
        for (int s = -1; s <= 1; s += 2) { // carved beasts at both ends of the ridge
            w.put(0, 12, s * 14, "spruce_log");
            w.put(0, 13, s * 15, "spruce_log[axis=z]");
            w.put(0, 13, s * 14, "spruce_log");
        }
        w.air(-1, 1, 13, 1, 3, 13);
        w.box(-2, 1, 14, -2, 3, 14, "spruce_log");
        w.box(2, 1, 14, 2, 3, 14, "spruce_log");
        w.put(-2, 4, 14, "soul_lantern");
        w.put(2, 4, 14, "soul_lantern");
        for (int z : new int[] {-6, 6}) {
            w.box(-1, 0, z - 1, 1, 0, z + 1, "cobblestone");
            w.put(0, 0, z, "hay_block");
            w.put(0, 1, z, "campfire");
            w.put(0, 8, z, "iron_chain");
            w.put(0, 9, z, "iron_chain");
            w.put(0, 10, z, "iron_chain");
            w.put(0, 7, z, "lantern[hanging=true]");
        }
        for (int s = -1; s <= 1; s += 2) { // tables along the sides
            for (int z = -4; z <= 4; z++) {
                w.put(s * 5, 1, z, "spruce_stairs[facing=" + (s < 0 ? "west" : "east") + "]");
                w.put(s * 4, 1, z, z % 4 == 0 ? "spruce_planks" : "spruce_slab[type=top]");
            }
            w.put(s * 4, 2, 2, "candle[candles=2,lit=true]");
            w.put(s * 5, 1, 10, "barrel[facing=up]");
            w.put(s * 5, 2, 10, "barrel[facing=up]");
        }
        w.approach(1, 15, "snow_block|cobblestone");
        w.box(-3, 1, -12, 3, 1, -10, "spruce_planks"); // the high seat
        w.box(-1, 1, -9, 1, 1, -9, "spruce_stairs[facing=north]");
        w.treasure("south");
        w.box(-1, 2, -12, 1, 4, -12, "stripped_spruce_wood");
        w.put(0, 2, -12, "dark_oak_stairs[facing=north]");
        w.put(-2, 2, -12, "soul_lantern");
        w.put(2, 2, -12, "soul_lantern");
        w.put(-2, 3, -13, "packed_ice");
        w.put(2, 3, -13, "packed_ice");
        w.loot(-5, 1, -8, "east", LootTables.VILLAGE_SNOWY_HOUSE);
        w.loot(5, 1, -8, "west", LootTables.IGLOO_CHEST);
    }

    // ------------------------------------------------------------------ Ashlands

    private static final String BLACK = "polished_blackstone_bricks*4|cracked_polished_blackstone_bricks*2|blackstone";

    private static void emberKeep(Works w) {
        w.pad(-16, -16, 16, 16, 20, "blackstone*3|basalt*2|tuff|magma_block", "blackstone|basalt");
        wall(w, 13, 6, BLACK);
        for (int cx = -13; cx <= 13; cx += 26) {
            for (int cz = -13; cz <= 13; cz += 26) {
                for (int y = 0; y <= 11; y++) {
                    w.ring(cx, y, cz, y % 11 == 0 ? -1 : 2.2, 3.4, BLACK);
                }
                w.ring(cx, 12, cz, 2.6, 3.4, "polished_blackstone_brick_wall");
                w.put(cx, 12, cz, "netherrack");
                w.put(cx, 13, cz, "fire");
            }
        }
        // Channels of lava from the keep to the wall, with a way across at the front.
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 8, -1, -9, s * 9, -1, 9, "polished_blackstone");
            w.box(s * 8, 0, -9, s * 9, 0, 9, "lava");
        }
        w.box(-2, 0, 6, 2, 0, 14, "polished_blackstone_bricks*3|gilded_blackstone");
        w.approach(2, 16, "polished_blackstone_bricks|blackstone");
        // The keep itself.
        w.walls(-6, 1, -10, 6, 9, 4, BLACK);
        w.box(-5, 0, -9, 5, 0, 3, "polished_blackstone*3|gilded_blackstone");
        w.box(-6, 10, -10, 6, 10, 4, "polished_blackstone_bricks");
        for (int i = -6; i <= 6; i += 2) {
            w.put(i, 11, -10, "polished_blackstone_bricks");
            w.put(i, 11, 4, "polished_blackstone_bricks");
        }
        for (int i = -10; i <= 4; i += 2) {
            w.put(-6, 11, i, "polished_blackstone_bricks");
            w.put(6, 11, i, "polished_blackstone_bricks");
        }
        for (int z = -7; z <= 1; z += 4) {
            w.box(-6, 3, z, -6, 6, z, "orange_stained_glass");
            w.box(6, 3, z, 6, 6, z, "orange_stained_glass");
            w.box(-4, 1, z, -4, 9, z, "polished_basalt");
            w.box(4, 1, z, 4, 9, z, "polished_basalt");
            w.put(-3, 4, z, "wall_torch[facing=east]");
            w.put(3, 4, z, "wall_torch[facing=west]");
        }
        w.air(-1, 1, 4, 1, 4, 4);
        w.box(-2, 1, -9, 2, 5, -9, "gilded_blackstone|polished_blackstone_bricks*2");
        w.box(-1, 2, -8, 1, 4, -8, "magma_block");
        w.treasure("south");
        w.loot(-3, 1, -8, "east", LootTables.NETHER_BRIDGE);
        w.loot(3, 1, -8, "west", LootTables.BASTION_OTHER);
        w.put(0, 9, -3, "shroomlight");
    }

    /** A square wall with battlements and a gate at the front. */
    private static void wall(Works w, int r, int high, String what) {
        w.walls(-r, 0, -r, r, high, r, what);
        w.walls(-r + 1, 0, -r + 1, r - 1, high - 1, r - 1, what);
        for (int i = -r; i <= r; i += 2) {
            for (int s = -1; s <= 1; s += 2) {
                w.put(i, high + 1, s * r, "polished_blackstone_bricks");
                w.put(s * r, high + 1, i, "polished_blackstone_bricks");
            }
        }
        w.air(-2, 1, r - 1, 2, 4, r);
        w.box(-2, 5, r - 1, 2, 5, r, "gilded_blackstone|polished_blackstone_bricks");
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 3, 4, r + 1, "soul_lantern");
            w.put(s * 3, 3, r + 1, "polished_blackstone_brick_stairs[facing=north,half=top]");
        }
    }

    private static void emberThrone(Works w) {
        w.roundPad(19.4, 20, "blackstone*3|basalt*3|magma_block", "blackstone|basalt");
        w.ring(0, -1, 0, 12.5, 16.5, "basalt");
        w.ring(0, 0, 0, 13.5, 15.5, "lava");
        w.disc(0, 0, 0, 12.5, "polished_blackstone_bricks*4|cracked_polished_blackstone_bricks|gilded_blackstone");
        w.ring(0, 0, 0, 6, 7, "magma_block|shroomlight");
        w.box(-2, 0, 11, 2, 0, 19, "polished_blackstone_bricks");
        for (int i = 0; i < 14; i++) { // claws of rock bending in over it
            double a = (i + 0.5) * Math.PI / 7;
            if (Math.abs(Math.cos(a)) < 0.25 && Math.sin(a) > 0) {
                continue;
            }
            int high = 9 + w.rng.nextInt(6);
            for (int y = 0; y <= high; y++) {
                double r = 17.5 - 5 * Math.pow(y / (double) high, 2);
                w.disc(Math.cos(a) * r, y, Math.sin(a) * r, 1.9 * (1 - y / (high + 1.5)) + 0.3, "basalt*3|blackstone*2|magma_block");
            }
        }
        w.approach(2, 19, "polished_blackstone_bricks|blackstone");
        for (int i = 0; i < 4; i++) { // the dais
            w.box(-6 + i, i + 1, -16 + i, 6 - i, i + 1, -8 - i, BLACK);
            w.box(-2, i + 1, -7 - i, 2, i + 1, -7 - i, "polished_blackstone_brick_stairs[facing=north]");
        }
        w.treasure("south");
        w.box(-2, 5, -15, 2, 11, -15, "polished_blackstone_bricks|gilded_blackstone");
        w.box(-1, 5, -14, 1, 9, -14, "crying_obsidian|obsidian*2");
        w.put(0, 5, -13, "polished_blackstone_brick_stairs[facing=north]");
        w.box(-3, 5, -15, -3, 14, -15, "basalt");
        w.box(3, 5, -15, 3, 14, -15, "basalt");
        w.put(-3, 15, -15, "shroomlight");
        w.put(3, 15, -15, "shroomlight");
        for (int s = -1; s <= 1; s += 2) {
            w.box(s * 8, 1, 4, s * 8, 2, 4, "polished_blackstone_bricks");
            w.put(s * 8, 3, 4, "netherrack");
            w.put(s * 8, 4, 4, "fire");
            w.loot(s * 5, 1, -7, "south", s < 0 ? LootTables.BASTION_TREASURE : LootTables.NETHER_BRIDGE);
        }
    }

    // ------------------------------------------------------------------ Gloomwood

    private static void chapel(Works w) {
        String stone = "stone_bricks*3|cracked_stone_bricks*2|andesite|cobblestone";
        w.pad(-13, -14, 13, 15, 18, "pale_moss_block*3|coarse_dirt|podzol|grass_block", "dirt");
        w.box(-5, 0, -12, 5, 0, 8, "polished_andesite*3|stone_bricks|cracked_stone_bricks");
        for (int z = -12; z <= 8; z++) { // the walls, worse off towards the front
            for (int s = -1; s <= 1; s += 2) {
                int high = 7 - (z > 0 ? w.rng.nextInt(1 + z / 2 + 1) : 0);
                w.box(s * 5, 1, z, s * 5, high, z, stone);
                if (Math.floorMod(z, 4) == 0 && z < 7 && z > -12) {
                    w.box(s * 5, 2, z, s * 5, 5, z, "light_gray_stained_glass_pane*2|black_stained_glass_pane|air");
                }
                if (Math.floorMod(z, 4) == 2) {
                    w.box(s * 6, 0, z, s * 6, 4, z, stone);
                    w.put(s * 6, 5, z, "stone_brick_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
                    w.foot(s * 6, -1, z, "cobblestone");
                }
            }
        }
        w.box(-5, 1, -12, 5, 7, -12, stone);
        for (int y = 2; y <= 8; y++) {
            for (int x = -2; x <= 2; x++) {
                if (Math.hypot(x, y - 5) <= 2.5) {
                    w.put(x, y, -12, "white_stained_glass|light_gray_stained_glass|gray_stained_glass");
                }
            }
        }
        for (int i = 0; i <= 5; i++) { // half the roof is still up
            for (int z = -13; z <= 8; z++) {
                if (z < -2 || w.rng.nextInt(8) > z + 3) {
                    w.put(-6 + i, 7 + i, z, "pale_oak_stairs[facing=east]");
                    w.put(6 - i, 7 + i, z, "pale_oak_stairs[facing=west]");
                }
            }
            w.box(-5 + i, 7 + i, -12, 5 - i, 7 + i, -12, stone);
        }
        w.box(0, 13, -13, 0, 13, -3, "pale_oak_slab");
        w.walls(-5, 1, 8, 5, 5, 8, stone);
        w.air(-1, 1, 8, 1, 4, 8);
        // A bell tower beside the door.
        w.box(-10, 0, 4, -6, 0, 8, stone);
        w.walls(-10, 1, 4, -6, 12, 8, stone);
        w.box(-9, 12, 5, -7, 12, 7, "pale_oak_planks");
        w.air(-6, 1, 6, -6, 2, 6);
        w.air(-9, 1, 5, -7, 11, 7);
        for (int y = 1; y <= 12; y++) {
            w.put(-9, y, 6, "ladder[facing=east]");
        }
        for (int x = -10; x <= -6; x += 4) {
            for (int z = 4; z <= 8; z += 4) {
                w.box(x, 13, z, x, 15, z, "pale_oak_log");
            }
        }
        for (int i = 0; i < 5; i++) {
            w.box(-11 + i, 16 + i, 3 + i, -5 - i, 16 + i, 9 - i, "pale_oak_planks*3|pale_oak_wood");
        }
        w.put(-8, 15, 6, "bell[attachment=ceiling]");
        // Pews and the altar.
        for (int z = -6; z <= 4; z += 2) {
            for (int s = -1; s <= 1; s += 2) {
                for (int x = 2; x <= 4; x++) {
                    if (w.rng.nextInt(5) > 0) {
                        w.put(s * x, 1, z, "pale_oak_stairs[facing=south]");
                    }
                }
            }
        }
        w.box(-3, 1, -11, 3, 1, -9, "polished_andesite");
        w.box(-1, 1, -8, 1, 1, -8, "polished_andesite_stairs[facing=north]");
        w.treasure("south");
        for (int x : new int[] {-3, -2, 2, 3}) {
            w.put(x, 2, -10, "candle[candles=3,lit=true]|candle[candles=4,lit=true]");
        }
        w.put(0, 1, 0, "pale_moss_carpet");
        w.approach(1, 15, "coarse_dirt|gravel");
        // The graveyard.
        for (int x : new int[] {8, 11}) {
            for (int z = -11; z <= 11; z += 4) {
                int y = w.ground(x, z, 2);
                w.put(x, y + 1, z, "stone_brick_wall|cobblestone_wall|mossy_stone_brick_wall|andesite_wall");
                if (w.rng.nextInt(3) == 0) {
                    w.put(x, y + 2, z, "stone_brick_slab");
                }
                w.put(x, y, z + 1, "coarse_dirt|soul_soil");
                w.put(x, y, z + 2, "coarse_dirt|soul_soil");
                if (w.rng.nextInt(3) == 0) {
                    w.put(x, y + 1, z + 1, "closed_eyeblossom");
                }
            }
        }
        for (int z = -14; z <= 15; z++) {
            w.put(13, 1, z, "iron_bars*5|air");
        }
        for (int x = 7; x <= 12; x++) {
            w.put(x, 1, -14, "iron_bars*5|air");
            w.put(x, 1, 15, "iron_bars*5|air");
        }
        w.loot(-8, 1, 5, "south", LootTables.WOODLAND_MANSION);
        w.put(4, 1, 13, "soul_lantern");
    }

    // ------------------------------------------------------------------ Redrock

    private static void outlawTown(Works w) {
        w.pad(-16, -15, 16, 15, 14, "red_sand*5|coarse_dirt|packed_mud", "red_sandstone|terracotta");
        w.box(-3, 0, -15, 3, 0, 15, "packed_mud*3|coarse_dirt*2|red_sand");
        front(w, -1, -8, "acacia_planks", "white_terracotta", true);
        front(w, -1, 6, "spruce_planks", "orange_terracotta", false);
        front(w, 1, -8, "oak_planks", "red_terracotta", false);
        front(w, 1, 6, "acacia_planks", "brown_terracotta", true);
        w.approach(2, 16, "packed_mud|coarse_dirt");
        // The well in the middle of the street.
        w.walls(-1, 1, -1, 1, 1, 1, "red_sandstone|cut_red_sandstone");
        w.box(-1, 0, -1, 1, 0, 1, "red_sandstone");
        w.box(0, -3, 0, 0, 0, 0, "water");
        w.put(0, -4, 0, "red_sandstone");
        w.put(0, 1, 0, "water");
        for (int s = -1; s <= 1; s += 2) {
            w.box(s, 2, 0, s, 3, 0, "acacia_fence");
        }
        w.box(-1, 4, -1, 1, 4, 1, "acacia_slab");
        w.put(0, 3, 0, "lantern[hanging=true]");
        // A water tower on long legs at the end of the street.
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -14; z <= -10; z += 4) {
                w.box(x, 1, z, x, 7, z, "stripped_spruce_log");
            }
        }
        for (int y = 8; y <= 12; y++) {
            w.ring(0, y, -12, y == 8 ? -1 : 2.2, 3.3, "spruce_planks*3|stripped_spruce_wood");
        }
        w.ring(0, 11, -12, -1, 2.2, "water");
        for (int i = 0; i < 4; i++) {
            w.disc(0, 13 + i, -12, 3.6 - i, "dark_oak_planks");
        }
        w.treasure("east");
        w.put(-12, 1, -10, "barrel[facing=up]");
        w.put(-12, 2, -10, "barrel[facing=up]");
        w.loot(12, 1, 7, "west", LootTables.VILLAGE_WEAPONSMITH);
        w.put(5, 1, 0, "hay_block");
        w.put(6, 1, 0, "hay_block[axis=x]");
        w.put(5, 2, 0, "hay_block[axis=x]");
        w.put(-6, 1, 0, "cactus");
        w.box(-8, 1, -1, -8, 3, 1, "cactus|air");
        for (int z = -1; z <= 1; z++) {
            w.put(-8, 0, z, "red_sand");
        }
        for (int s = -1; s <= 1; s += 2) {
            w.put(s * 4, 1, 14, "acacia_fence");
            w.box(s * 4, 2, 14, s * 4, 6, 14, "acacia_fence");
            w.put(s * 4, 0, 14, "red_sandstone");
        }
        w.box(-5, 7, 14, 5, 7, 14, "stripped_acacia_log[axis=x]");
        w.put(0, 6, 14, "skeleton_skull");
    }

    /** A house with a tall false front on the street, which runs along z. */
    private static void front(Works w, int side, int z, String wood, String paint, boolean saloon) {
        int near = side * 6;
        int far = side * 13;
        int a = z - 4;
        int b = z + 4;
        w.box(near, 0, a, far, 0, b, "spruce_planks*3|oak_planks");
        w.walls(near, 1, a, far, 4, b, wood);
        w.box(near, 5, a, far, 5, b, "spruce_planks");
        w.box(near, 5, a, near, 7, b, paint);
        w.box(near, 8, z - 2, near, 8, z + 2, paint);
        w.box(near, 6, z - 2, near, 6, z + 2, saloon ? "gold_block|yellow_terracotta*2" : "black_terracotta|gray_terracotta");
        for (int c : new int[] {a, b}) {
            w.box(near, 1, c, near, 8, c, "stripped_spruce_log");
            w.box(far, 1, c, far, 5, c, "stripped_spruce_log");
        }
        w.air(near, 1, z, near, 2, z);
        for (int dz = -2; dz <= 2; dz += 4) {
            w.box(near, 2, z + dz, near, 3, z + dz, "glass_pane");
            w.put(far, 2, z + dz, "glass_pane");
        }
        // The porch.
        for (int p = a; p <= b; p++) {
            for (int out = 1; out <= 2; out++) {
                w.put(near - side * out, 0, p, "spruce_planks");
                w.put(near - side * out, 4, p, "spruce_slab[type=bottom]");
            }
        }
        for (int c : new int[] {a, b}) {
            w.box(near - side * 2, 1, c, near - side * 2, 3, c, "spruce_fence");
        }
        w.put(near + side * 3, 4, z, "lantern[hanging=true]");
        if (saloon) {
            w.box(far - side * 2, 1, z - 2, far - side * 2, 1, z + 2, "spruce_planks");
            w.put(far - side * 2, 2, z + 1, "candle[candles=2,lit=true]");
            w.put(near + side * 2, 1, b - 2, "spruce_fence");
            w.put(near + side * 2, 2, b - 2, "spruce_pressure_plate");
        }
    }

    // ------------------------------------------------------------------ far places

    /** The way to the End, which needs twelve eyes as ever. */
    private static void starGate(Works w) {
        w.roundPad(10.4, 16, "end_stone*3|end_stone_bricks|obsidian", "end_stone|stone");
        w.ring(0, 0, 0, 6, 7.2, "purpur_block|obsidian");
        w.box(-4, 0, -4, 4, 0, 4, "end_stone_bricks");
        w.box(-3, 1, -3, 3, 1, 3, "end_stone_brick_slab");
        w.box(-1, 0, -1, 1, 0, 1, "obsidian");
        w.box(-1, -1, -1, 1, -1, 1, "obsidian");
        w.box(-2, 1, -2, 2, 1, 2, "end_stone_bricks");
        w.air(-1, 1, -1, 1, 1, 1);
        for (int i = -1; i <= 1; i++) { // each faces the middle
            w.put(i, 1, -2, frame(w, "south"));
            w.put(i, 1, 2, frame(w, "north"));
            w.put(-2, 1, i, frame(w, "east"));
            w.put(2, 1, i, frame(w, "west"));
        }
        for (int i = 0; i < 6; i++) {
            double a = (i + 0.5) * Math.PI / 3;
            int high = 7 + w.rng.nextInt(6);
            for (int y = 0; y <= high; y++) {
                w.disc(Math.cos(a) * (9 - y * 0.12), y, Math.sin(a) * (9 - y * 0.12), 1.5 * (1 - y / (high + 2.0)) + 0.2, "obsidian*4|crying_obsidian");
            }
            w.put((int) Math.round(Math.cos(a) * (9 - high * 0.12)), high + 1, (int) Math.round(Math.sin(a) * (9 - high * 0.12)), "end_rod");
        }
        w.put(-5, 1, -5, "end_stone_brick_wall");
        w.put(-5, 2, -5, "soul_lantern");
        w.put(5, 1, -5, "end_stone_brick_wall");
        w.put(5, 2, -5, "soul_lantern");
        w.loot(0, 1, -6, "south", LootTables.STRONGHOLD_CROSSING);
    }

    private static String frame(Works w, String facing) {
        return "end_portal_frame[facing=" + facing + ",eye=" + (w.rng.nextInt(8) == 0) + "]";
    }

    private static void wreck(Works w) {
        String plank = "spruce_planks*4|dark_oak_planks*2|stripped_spruce_wood";
        for (int z = -11; z <= 11; z++) {
            double t = z / 11.0;
            double wide = 4.2 * Math.sqrt(Math.max(0.03, 1 - Math.pow(Math.abs(t), t > 0 ? 2.2 : 5)));
            int rise = (int) Math.round(2.5 * t * t + (z < -6 ? 2 : 0));
            for (int y = 0; y <= 5 + rise; y++) {
                double r = wide * Math.min(1, 0.45 + y * 0.16);
                int x = (int) Math.round(r);
                boolean gone = w.rng.nextInt(9) == 0 || z > 1 && z < 6 && y > 1; // broken open amidships
                for (int s = -1; s <= 1; s += 2) {
                    if (!gone || y == 0) {
                        w.put(s * x, y, z, plank);
                    }
                }
                if (y == 0 || y == 4 && w.rng.nextInt(5) > 0 && (z < 0 || z > 7)) {
                    w.box(-x, y, z, x, y, z, plank);
                }
            }
            w.foot(0, -1, z, "spruce_log");
        }
        w.box(0, 1, -3, 0, 13, -3, "stripped_spruce_log");
        w.box(-4, 10, -3, 4, 10, -3, "stripped_spruce_log[axis=x]");
        w.box(-3, 8, -3, -1, 9, -3, "white_wool|light_gray_wool");
        for (int i = 0; i < 9; i++) { // the other mast lies on the bottom
            w.put(3 + i, Math.max(w.ground(3 + i, 7, 5) + 1, 5 - i), 7, "stripped_spruce_log[axis=x]");
        }
        w.loot(0, 1, -8, "south", LootTables.SHIPWRECK_TREASURE);
        w.loot(1, 1, 8, "north", LootTables.SHIPWRECK_SUPPLY);
        w.loot(-1, 1, -6, "south", LootTables.BURIED_TREASURE);
        w.put(0, 1, -5, "sea_lantern");
    }
}
