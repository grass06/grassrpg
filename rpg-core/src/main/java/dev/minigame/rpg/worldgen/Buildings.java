package dev.minigame.rpg.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Draws the buildings of a city. Every one fits any lot at least {@link #MIN_WIDTH} wide and {@link #DEPTH} deep. */
public final class Buildings {

    public static final int MIN_WIDTH = 8;
    public static final int DEPTH = 10;

    public enum Kind {
        HOUSE, MARKET, TAVERN, BAKERY, SMITHY, CARPENTER, TAILOR, CHAPEL, LIBRARY, GUARDHOUSE, WELL, FARM, GARDEN;

        /** Somewhere people without a trade of their own spend the day. */
        public boolean outdoors() {
            return this == WELL || this == FARM || this == GARDEN || this == MARKET;
        }
    }

    private Buildings() {
    }

    /** Draws a building for a lot {@code width} wide; the same seed always gives the same building. */
    public static Design design(Kind kind, int width, Style style, long seed) {
        Random r = new Random(seed);
        return switch (kind) {
            case HOUSE -> house(width, style, r);
            case TAVERN -> tavern(width, style);
            case BAKERY, SMITHY, CARPENTER, TAILOR, LIBRARY -> workshop(kind, width, style);
            case CHAPEL -> chapel(width, style);
            case GUARDHOUSE -> guardhouse(width, style);
            case MARKET -> market(width, style);
            case WELL -> well(width, style);
            case FARM -> farm(width, style, r);
            case GARDEN -> garden(width, style, r);
        };
    }

    // ------------------------------------------------------------------ the shell most buildings share

    /** A timber-framed building: where it stands on its lot and how high its walls go. */
    private record Shell(int x1, int x2, int z1, int z2, int top, int door) {
    }

    private static Shell shell(Canvas c, Style s, int width, int maxWide, int deep, int storeys, boolean sideways) {
        int wide = Math.min(maxWide, width - 2);
        wide -= (wide + 1) % 2; // odd, so the door and the ridge sit in the middle
        int x1 = (width - wide) / 2;
        int x2 = x1 + wide - 1;
        int z1 = 1;
        int z2 = z1 + deep - 1;
        int top = 4 * storeys;
        int mid = (x1 + x2) / 2;
        c.fill(x1, -1, z1, x2, -1, z2, s.planks());
        c.walls(x1, -1, z1, x2, 0, z2, s.stone());
        c.walls(x1, 1, z1, x2, top - 1, z2, s.plaster());
        for (int storey = 1; storey <= storeys; storey++) {
            int y = 4 * storey - 1;
            c.fill(x1, y, z1, x2, y, z1, s.beam("x"));
            c.fill(x1, y, z2, x2, y, z2, s.beam("x"));
            c.fill(x1, y, z1, x1, y, z2, s.beam("z"));
            c.fill(x2, y, z1, x2, y, z2, s.beam("z"));
            if (storey < storeys) {
                c.fill(x1 + 1, y, z1 + 1, x2 - 1, y, z2 - 1, s.planks());
            }
            int sill = y - 2;
            int zMid = (z1 + z2) / 2;
            c.windowZ(x1, sill, zMid);
            c.windowZ(x2, sill, zMid);
            for (int x : new int[] {mid - 2, mid + 2}) {
                if (x > x1 && x < x2) {
                    c.windowX(x, sill, z1);
                    c.windowX(x, sill, z2);
                }
            }
            if (storey > 1) {
                c.windowX(mid, sill, z1);
            }
        }
        for (int x : new int[] {x1, x2}) {
            for (int z : new int[] {z1, z2}) {
                c.fill(x, 0, z, x, top - 1, z, s.beam("y"));
            }
        }
        c.roof(x1, z1, x2, z2, top, sideways, s.roof(), s.plaster());
        // A tie beam across the middle carries the light.
        int zMid = (z1 + z2) / 2;
        c.fill(x1, top - 1, zMid, x2, top - 1, zMid, s.beam("x"));
        c.set(mid, top - 2, zMid, "lantern[hanging=true]");
        if (storeys > 1) {
            c.set(mid + 1, 2, zMid, "lantern[hanging=true]");
        }
        c.door(mid, z1, s.wood());
        c.set(mid, -1, 0, s.stone());
        return new Shell(x1, x2, z1, z2, top, mid);
    }

    /** A ladder to the upper floor in the back corner right of the door. */
    private static void ladder(Canvas c, Shell b) {
        for (int y = 0; y <= 3; y++) {
            c.set(b.x2 - 1, y, b.z2 - 1, "ladder[facing=north]");
        }
    }

    private static Design finish(Canvas c, int entrance, Pos... spots) {
        return new Design(c.blocks(), c.signs(), entrance, List.of(spots));
    }

    // ------------------------------------------------------------------ homes

    private static Design house(int width, Style s, Random r) {
        Canvas c = new Canvas();
        int storeys = 1 + r.nextInt(2);
        Shell b = shell(c, s, width, r.nextBoolean() ? 9 : 7, 6 + r.nextInt(2), storeys, r.nextBoolean());
        int bedY = storeys > 1 ? 4 : 0;
        c.bed(b.x1 + 1, b.z2 - 2, bedY, s.colour());
        if (b.x2 - b.x1 >= 6) {
            c.bed(b.x1 + 2, b.z2 - 2, bedY, s.colour());
        }
        if (storeys > 1) {
            ladder(c, b);
            c.set(b.x1 + 1, 0, b.z2 - 1, "bookshelf");
            c.set(b.x1 + 1, 4, b.z1 + 1, "barrel[facing=up]");
        }
        c.set(b.x1 + 1, 0, b.z1 + 1, "crafting_table");
        c.set(b.x2 - 1, 0, b.z1 + 1, r.nextBoolean() ? "furnace[facing=west]" : "smoker[facing=west]");
        String flower = List.of("poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet").get(r.nextInt(5));
        for (int x = b.x1; x <= b.x2; x++) {
            if (Math.abs(x - b.door) >= 2) {
                c.set(x, -1, 0, "grass_block");
                c.set(x, 0, 0, flower);
            }
        }
        if (r.nextBoolean()) {
            c.lamp(width - 1, 0, s.wood());
        }
        return finish(c, b.door, new Pos(b.door, 0, b.z1 + 2), new Pos(b.door + 1, 0, b.z1 + 2));
    }

    // ------------------------------------------------------------------ trades

    private static Design workshop(Kind kind, int width, Style s) {
        Canvas c = new Canvas();
        Shell b = shell(c, s, width, 9, 7, kind == Kind.LIBRARY ? 2 : 1, true);
        int left = b.x1 + 1;
        int right = b.x2 - 1;
        int back = b.z2 - 1;
        String sign;
        switch (kind) {
            case BAKERY -> {
                sign = "Bakery";
                c.set(left, 0, back, "smoker[facing=north,lit=true]");
                c.set(left + 1, 0, back, "smoker[facing=north,lit=true]");
                c.set(right, 0, back, "hay_block");
                c.set(right, 1, back, "hay_block");
                c.set(left, 0, b.z1 + 1, "barrel[facing=up]");
                c.set(right, 0, b.z1 + 1, "composter");
            }
            case SMITHY -> {
                sign = "Smithy";
                c.set(left, 0, back, "blast_furnace[facing=north,lit=true]");
                c.set(left + 1, 0, back, "furnace[facing=north,lit=true]");
                c.set(right, 0, back, "smithing_table");
                c.set(left, 0, b.z1 + 1, "grindstone[face=floor,facing=north]");
                c.set(right, 0, b.z1 + 1, "water_cauldron[level=3]");
            }
            case CARPENTER -> {
                sign = "Carpenter";
                c.set(left, 0, back, "crafting_table");
                c.set(left + 1, 0, back, "stonecutter[facing=north]");
                c.fill(right, 0, back, right, 1, back, s.beam("x"));
                c.set(right, 0, b.z1 + 1, "fletching_table");
                c.set(left, 0, b.z1 + 1, s.planks());
            }
            case TAILOR -> {
                sign = "Tailor";
                c.set(left, 0, back, "loom[facing=north]");
                c.set(left + 1, 0, back, "loom[facing=north]");
                c.set(right, 0, back, s.colour() + "_wool");
                c.set(right, 1, back, "white_wool");
                c.set(left, 0, b.z1 + 1, "yellow_wool");
                c.set(right, 0, b.z1 + 1, "light_blue_wool");
            }
            default -> {
                sign = "Library";
                for (int y = 0; y <= 5; y += y == 1 ? 3 : 1) { // two shelves high on both floors
                    c.fill(left, y, b.z1 + 1, left, y, back, "bookshelf");
                }
                c.fill(left + 1, 0, back, b.door, 1, back, "bookshelf");
                c.set(right, 0, b.z1 + 1, "cartography_table");
                ladder(c, b);
                c.set(right, 4, b.z1 + 1, "lectern[facing=south]");
            }
        }
        c.sign(b.door - 1, 1, 0, s.wood(), sign);
        awning(c, b, s);
        c.lamp(0, 0, s.wood());
        return finish(c, b.door, new Pos(b.door, 0, b.z1 + 3));
    }

    /** A striped cloth shade over the front of a shop. */
    private static void awning(Canvas c, Shell b, Style s) {
        for (int x = b.x1; x <= b.x2; x++) {
            c.set(x, 3, 0, x % 2 == 0 ? s.colour() + "_wool" : "white_wool");
        }
    }

    private static Design tavern(int width, Style s) {
        Canvas c = new Canvas();
        Shell b = shell(c, s, width, 11, 8, 2, true);
        int back = b.z2 - 1;
        c.fill(b.x1 + 1, 0, back, b.x1 + 2, 0, back, "barrel[facing=north]");
        c.set(b.x1 + 1, 1, back, "barrel[facing=north]");
        ladder(c, b);
        for (int x : new int[] {b.x1 + 1, b.x2 - 1}) {
            c.set(x, 0, b.z1 + 2, s.wood() + "_fence");
            c.set(x, 1, b.z1 + 2, s.wood() + "_pressure_plate");
            c.set(x, 0, b.z1 + 1, s.wood() + "_stairs[facing=north]");
            c.set(x, 0, b.z1 + 3, s.wood() + "_stairs[facing=south]");
        }
        for (int x = b.x1 + 1; x < b.x2 - 1; x += 2) { // rooms to let
            c.bed(x, back - 1, 4, s.colour());
        }
        c.sign(b.door - 1, 1, 0, s.wood(), "Tavern");
        awning(c, b, s);
        c.lamp(0, 0, s.wood());
        c.lamp(width - 1, 0, s.wood());
        return finish(c, b.door, new Pos(b.door, 0, b.z1 + 5));
    }

    private static Design market(int width, Style s) {
        Canvas c = new Canvas();
        c.fill(0, -1, 0, width - 1, -1, DEPTH - 1, s.floor());
        int mid = width / 2;
        List<String> goods = List.of("melon", "hay_block", "pumpkin", "barrel[facing=up]");
        int g = 0;
        // A row of stalls down each side of the way in.
        for (int side : new int[] {0, width - 3}) {
            for (int z : new int[] {1, 6}) {
                for (int x : new int[] {side, side + 2}) {
                    for (int dz : new int[] {0, 2}) {
                        c.fill(x, 0, z + dz, x, 1, z + dz, s.wood() + "_fence");
                    }
                }
                for (int x = side; x <= side + 2; x++) {
                    c.fill(x, 2, z, x, 2, z + 2, x == side + 1 ? "white_wool" : s.colour() + "_wool");
                }
                c.set(side + 1, 0, z + 1, goods.get(g++ % goods.size()));
                c.set(side == 0 ? side + 2 : side, 0, z + 1, s.wood() + "_slab[type=top]");
            }
        }
        c.lamp(side(mid, width), DEPTH - 1, s.wood());
        return finish(c, mid, new Pos(mid, 0, 7), new Pos(mid, 0, 4), new Pos(mid, 0, 2));
    }

    private static int side(int mid, int width) {
        return mid - 1 >= 3 && mid - 1 < width - 3 ? mid - 1 : mid;
    }

    // ------------------------------------------------------------------ public buildings

    private static Design chapel(int width, Style s) {
        Canvas c = new Canvas();
        int wide = Math.min(9, width - 2);
        wide -= (wide + 1) % 2;
        int x1 = (width - wide) / 2;
        int x2 = x1 + wide - 1;
        int mid = (x1 + x2) / 2;
        int z2 = DEPTH - 2;
        c.fill(x1, -1, 1, x2, -1, z2, s.floor());
        c.walls(x1, -1, 1, x2, 5, z2, s.stone());
        c.roof(x1, 1, x2, z2, 6, false, s.roof(), s.stone());
        for (int z = 4; z <= z2 - 2; z += 2) {
            for (int x : new int[] {x1, x2}) {
                c.fill(x, 1, z, x, 3, z, s.colour() + "_stained_glass_pane[north=true,south=true]");
            }
        }
        c.fill(mid, 2, z2, mid, 4, z2, "yellow_stained_glass_pane[east=true,west=true]");
        // The bell tower stands over the door.
        c.walls(mid - 1, 0, 1, mid + 1, 12, 3, s.stone());
        c.fill(mid, 0, 1, mid, 12, 3, Canvas.AIR);
        c.fill(mid, 2, 1, mid, 12, 1, s.stone());
        c.fill(mid, 3, 3, mid, 12, 3, s.stone());
        c.fill(mid - 1, 9, 1, mid + 1, 10, 3, Canvas.AIR);
        for (int x : new int[] {mid - 1, mid + 1}) {
            for (int z : new int[] {1, 3}) {
                c.fill(x, 9, z, x, 10, z, s.stone());
            }
        }
        c.fill(mid - 1, 11, 1, mid + 1, 12, 3, s.stone());
        c.fill(mid - 1, 8, 1, mid + 1, 8, 3, s.planks());
        c.set(mid, 10, 2, "bell[attachment=ceiling,facing=north]");
        c.spire(mid - 2, 0, mid + 2, 4, 13, s.roof());
        c.door(mid, 1, s.wood());
        c.fill(x1, 5, 5, x2, 5, 5, s.beam("x"));
        c.set(mid, 4, 5, "lantern[hanging=true]");
        for (int z = 4; z <= z2 - 3; z += 2) {
            for (int x = x1 + 1; x < x2; x++) {
                if (x != mid) {
                    c.set(x, 0, z, s.wood() + "_stairs[facing=north]");
                }
            }
        }
        c.fill(mid, 0, 2, mid, 0, z2 - 2, s.colour() + "_carpet");
        c.set(mid, 0, z2 - 1, "lectern[facing=north]");
        c.set(mid - 1, 0, z2 - 1, "candle[candles=3,lit=true]");
        c.set(mid + 1, 0, z2 - 1, "candle[candles=3,lit=true]");
        c.set(mid, -1, 0, s.stone());
        return finish(c, mid, new Pos(mid, 0, z2 - 2));
    }

    private static Design guardhouse(int width, Style s) {
        Canvas c = new Canvas();
        int x1 = (width - 7) / 2;
        int x2 = x1 + 6;
        int mid = x1 + 3;
        c.fill(x1, -1, 1, x2, -1, 7, s.floor());
        c.walls(x1, -1, 1, x2, 9, 7, s.stone());
        for (int y : new int[] {4, 9}) {
            c.fill(x1 + 1, y, 2, x2 - 1, y, 6, s.planks());
        }
        c.battlements(x1, 1, x2, 7, 10, s.stone());
        for (int y : new int[] {2, 6}) {
            c.set(x1, y, 4, "iron_bars[north=true,south=true]");
            c.set(x2, y, 4, "iron_bars[north=true,south=true]");
            c.set(mid, y, 7, "iron_bars[east=true,west=true]");
        }
        c.set(mid, 6, 1, "iron_bars[east=true,west=true]");
        for (int y = 0; y <= 9; y++) {
            c.set(x2 - 1, y, 6, "ladder[facing=north]");
        }
        c.set(mid, 3, 4, "lantern[hanging=true]");
        c.set(mid, 8, 4, "lantern[hanging=true]");
        c.bed(x1 + 1, 5, 5, s.colour());
        c.bed(x1 + 2, 5, 5, s.colour());
        c.set(x1 + 1, 0, 6, "barrel[facing=up]");
        c.set(x1 + 1, 0, 2, "target");
        c.door(mid, 1, s.wood());
        c.set(mid, -1, 0, s.stone());
        c.sign(mid - 1, 1, 0, s.wood(), "City Guard");
        c.lamp(x2, 0, s.wood());
        return finish(c, mid, new Pos(mid, 0, 3), new Pos(mid + 1, 0, 3));
    }

    // ------------------------------------------------------------------ open places

    private static Design well(int width, Style s) {
        Canvas c = new Canvas();
        c.fill(0, -1, 0, width - 1, -1, DEPTH - 1, s.floor());
        int mid = width / 2;
        c.fill(mid - 1, -3, 4, mid + 1, -1, 6, s.stone());
        c.walls(mid - 1, 0, 4, mid + 1, 0, 6, s.stone());
        c.set(mid, -2, 5, "water");
        c.set(mid, -1, 5, "water");
        c.set(mid, 0, 5, "water");
        for (int x : new int[] {mid - 1, mid + 1}) {
            for (int z : new int[] {4, 6}) {
                c.fill(x, 1, z, x, 2, z, s.wood() + "_fence");
            }
        }
        c.spire(mid - 1, 4, mid + 1, 6, 3, s.roof());
        c.set(1, 0, 4, s.wood() + "_stairs[facing=west]");
        c.set(1, 0, 5, s.wood() + "_stairs[facing=west]");
        c.set(width - 2, 0, 4, s.wood() + "_stairs[facing=east]");
        c.set(width - 2, 0, 5, s.wood() + "_stairs[facing=east]");
        for (int x : new int[] {0, width - 1}) {
            c.lamp(x, 0, s.wood());
            c.lamp(x, DEPTH - 1, s.wood());
        }
        return finish(c, mid, new Pos(mid, 0, 2), new Pos(mid - 2, 0, 2), new Pos(mid + 2, 0, 2));
    }

    private static Design farm(int width, Style s, Random r) {
        Canvas c = new Canvas();
        int mid = width / 2;
        List<String> crops = List.of("wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]");
        String left = crops.get(r.nextInt(crops.size()));
        String right = crops.get(r.nextInt(crops.size()));
        for (int x = 1; x < width - 1; x++) {
            for (int z = 2; z < DEPTH - 1; z++) {
                if (x == mid) {
                    c.set(x, -1, z, "dirt_path");
                } else if (z == 5) {
                    c.set(x, -2, z, "dirt"); // keeps the channel from draining away
                    c.set(x, -1, z, "water");
                } else {
                    c.set(x, -1, z, "farmland[moisture=7]");
                    c.set(x, 0, z, x < mid ? left : right);
                }
            }
        }
        c.walls(0, 0, 1, width - 1, 0, DEPTH - 1, s.wood() + "_fence");
        c.set(mid, 0, 1, Canvas.AIR);
        c.set(mid, -1, 1, "dirt_path");
        c.set(mid, -1, 0, "dirt_path");
        for (int x : new int[] {0, width - 1}) {
            c.set(x, 1, 1, s.wood() + "_fence");
            c.set(x, 2, 1, "lantern");
        }
        c.set(1, 0, 0, "composter");
        return finish(c, mid, new Pos(mid, 0, 6), new Pos(mid, 0, 4), new Pos(mid, 0, 8));
    }

    private static Design garden(int width, Style s, Random r) {
        Canvas c = new Canvas();
        int mid = width / 2;
        c.fill(0, -1, 0, width - 1, -1, DEPTH - 1, "grass_block");
        c.fill(mid, -1, 0, mid, -1, DEPTH - 1, s.street().get(0));
        c.fill(1, -1, 4, width - 2, -1, 4, s.street().get(0));
        List<String> flowers = List.of("poppy", "dandelion", "cornflower", "allium", "oxeye_daisy", "pink_tulip", "short_grass");
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < DEPTH; z++) {
                if (x != mid && z != 4 && r.nextInt(3) == 0) {
                    c.set(x, 0, z, flowers.get(r.nextInt(flowers.size())));
                }
            }
        }
        for (int x : new int[] {1, width - 2}) {
            tree(c, x, 7, r.nextBoolean() ? "oak" : "birch");
        }
        c.set(1, 0, 3, s.wood() + "_stairs[facing=north]");
        c.set(width - 2, 0, 3, s.wood() + "_stairs[facing=north]");
        c.lamp(mid - 1, 3, s.wood());
        return finish(c, mid, new Pos(mid, 0, 4), new Pos(mid + 2, 0, 4), new Pos(mid, 0, 8));
    }

    private static void tree(Canvas c, int x, int z, String wood) {
        String leaves = wood + "_leaves[persistent=true]";
        c.fill(x - 1, 3, z - 1, x + 1, 4, z + 1, leaves);
        c.set(x, 5, z, leaves);
        c.fill(x, 0, z, x, 3, z, wood + "_log[axis=y]");
        c.set(x, -1, z, "dirt");
    }

    /** Every building, for checks that want to look at them all. */
    static List<Design> samples(Style style) {
        List<Design> all = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            for (int width = MIN_WIDTH; width <= 17; width++) {
                for (long seed = 0; seed < 8; seed++) {
                    all.add(design(kind, width, style, seed));
                }
            }
        }
        return all;
    }
}
