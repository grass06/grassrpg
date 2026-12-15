package dev.minigame.rpg.worldgen;

import java.util.List;

/**
 * Draws the castle in the middle of a city: a walled courtyard with corner towers and a gatehouse
 * around a furnished three-storey keep. Drawn with the gate to the north, centred on its origin.
 */
public final class Castle {

    /** Height of the tallest thing, the keep's flagpole. */
    public static final int HEIGHT = 24;
    private static final int WALL = 6;
    private static final int TOWER = 10;

    private Castle() {
    }

    /** A castle whose outermost blocks are {@code halfX}/{@code halfZ} from its centre. */
    public static Design design(int halfX, int halfZ, Style s) {
        Canvas c = new Canvas();
        int w = halfX - 1; // the line of the wall; towers stick out one further
        int l = halfZ - 1;
        c.fill(-w, -1, -l, w, -1, l, s.floor());

        // Curtain wall with a walkway behind the battlements.
        c.walls(-w, 0, -l, w, WALL, l, s.stone());
        c.walls(-w + 1, WALL - 1, -l + 1, w - 1, WALL - 1, l - 1, s.stoneTrim() + "_slab[type=top]");
        c.battlements(-w, -l, w, l, WALL + 1, s.stone());

        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                tower(c, s, sx * (w - 1), sz * (l - 1), -sx, -sz);
            }
        }
        gatehouse(c, s, -l);
        keep(c, s, Math.min(w - 5, 5), Math.min(l - 5, 5));
        for (int x : new int[] {-2, 2}) { // lights along the way from the gate to the keep
            c.lamp(x, -l + 2, s.wood());
        }
        // The courtyard's everyday clutter, in the back where nobody has to walk.
        c.set(-w + 4, 0, l - 2, "hay_block");
        c.set(-w + 5, 0, l - 2, "hay_block");
        c.set(w - 4, 0, l - 2, "barrel[facing=up]");
        c.set(w - 5, 0, l - 2, "target");
        return new Design(c.blocks(), c.signs(), 0, List.of(new Pos(-2, 0, -halfZ - 1), new Pos(2, 0, -halfZ - 1)));
    }

    /** A hollow 5x5 tower centred on (x, z), its doorway facing the courtyard. */
    private static void tower(Canvas c, Style s, int x, int z, int inX, int inZ) {
        c.fill(x - 2, -1, z - 2, x + 2, -1, z + 2, s.stone());
        c.fill(x - 1, 0, z - 1, x + 1, TOWER, z + 1, Canvas.AIR);
        c.walls(x - 2, 0, z - 2, x + 2, TOWER, z + 2, s.stone());
        c.fill(x - 1, WALL - 1, z - 1, x + 1, WALL - 1, z + 1, s.planks());
        c.fill(x - 1, TOWER, z - 1, x + 1, TOWER, z + 1, s.planks());
        c.spire(x - 2, z - 2, x + 2, z + 2, TOWER + 1, s.roof());
        // In from the courtyard, and out along the wall from the floor above.
        c.fill(x + 2 * inX, 0, z, x + 2 * inX, 1, z, Canvas.AIR);
        c.fill(x + 2 * inX, WALL, z, x + 2 * inX, WALL + 1, z, Canvas.AIR);
        c.fill(x, WALL, z + 2 * inZ, x, WALL + 1, z + 2 * inZ, Canvas.AIR);
        for (int y = 0; y < WALL; y++) {
            c.set(x - inX, y, z - inZ, "ladder[facing=" + (inZ > 0 ? "south" : "north") + "]");
        }
        c.set(x, WALL - 2, z, "lantern[hanging=true]");
        c.set(x, TOWER - 1, z, "lantern[hanging=true]");
        c.windowX(x, TOWER - 2, z - 2 * inZ);
        c.windowZ(x - 2 * inX, TOWER - 2, z);
    }

    private static void gatehouse(Canvas c, Style s, int z) {
        c.fill(-3, 0, z - 1, 3, WALL + 2, z + 1, s.stone());
        c.fill(-1, 0, z - 1, 1, 3, z + 1, Canvas.AIR);
        c.set(-1, 3, z - 1, s.stoneTrim() + "_stairs[half=top,facing=west]");
        c.set(1, 3, z - 1, s.stoneTrim() + "_stairs[half=top,facing=east]");
        c.fill(-1, 4, z, 1, 4, z, "iron_bars[east=true,west=true]");
        c.fill(-1, 4, z - 1, 1, 4, z - 1, s.stone());
        c.fill(-1, -1, z - 1, 1, -1, z + 1, s.floor());
        c.battlements(-3, z - 1, 3, z + 1, WALL + 3, s.stone());
        c.set(-3, WALL + 4, z - 1, "lantern");
        c.set(3, WALL + 4, z - 1, "lantern");
        c.fill(-3, WALL, z + 1, 3, WALL + 1, z + 1, Canvas.AIR); // the walkway runs through
    }

    private static void keep(Canvas c, Style s, int kx, int kz) {
        int top = 15;
        c.fill(-kx, -1, -kz, kx, -1, kz, s.floor());
        c.walls(-kx, 0, -kz, kx, top, kz, s.stone());
        for (int y : new int[] {5, 10, 15}) {
            c.fill(-kx + 1, y, -kz + 1, kx - 1, y, kz - 1, s.planks());
            c.walls(-kx, y, -kz, kx, y, kz, s.beam("y"));
        }
        for (int sx : new int[] {-kx, kx}) {
            for (int sz : new int[] {-kz, kz}) {
                c.fill(sx, 0, sz, sx, top + 3, sz, s.stone());
                c.set(sx, top + 4, sz, "lantern");
            }
        }
        c.battlements(-kx, -kz, kx, kz, top + 1, s.stone());
        for (int floor = 0; floor < 3; floor++) {
            int y = floor * 5 + 2;
            for (int t : new int[] {-2, 0, 2}) {
                if (Math.abs(t) < kz) {
                    tall(c, -kx, y, t, false);
                    tall(c, kx, y, t, false);
                }
                if (Math.abs(t) < kx) {
                    if (floor > 0) {
                        tall(c, t, y, -kz, true);
                    }
                    tall(c, t, y, kz, true);
                }
            }
            c.set(0, floor * 5 + 4, 0, "lantern[hanging=true]");
        }
        // Way in
        c.fill(0, 0, -kz, 0, 2, -kz, Canvas.AIR);
        c.set(-1, 3, -kz - 1, "lantern");
        c.set(-1, 2, -kz - 1, s.stone());
        c.set(1, 3, -kz - 1, "lantern");
        c.set(1, 2, -kz - 1, s.stone());

        // Ground floor: the throne room
        c.fill(0, 0, -kz + 1, 0, 0, kz - 2, s.colour() + "_carpet");
        c.set(0, 0, kz - 1, s.stoneTrim() + "_stairs[facing=south]");
        for (int x : new int[] {-1, 1}) {
            c.fill(x, 0, kz - 1, x, 1, kz - 1, s.stone());
            c.set(x, 2, kz - 1, s.colour() + "_banner[rotation=8]");
        }
        // First floor: the war room
        c.set(0, 6, kz - 2, "cartography_table");
        c.set(-1, 6, kz - 1, "bookshelf");
        c.set(0, 6, kz - 1, "lectern[facing=north]");
        // Second floor: the ruler's chamber
        c.bed(0, kz - 2, 11, s.colour());
        c.set(1, 11, kz - 1, "barrel[facing=up]");
        c.set(-kx + 1, 11, -kz + 1, "bookshelf");
        // One ladder runs from the hall to the roof.
        for (int y = 0; y <= top; y++) {
            c.set(kx - 1, y, -kz + 1, "ladder[facing=south]");
        }
        // The kingdom's flag
        c.fill(0, top + 1, 0, 0, top + 7, 0, s.wood() + "_fence");
        for (int x = 1; x <= 4; x++) {
            c.fill(x, top + 5, 0, x, top + 7, 0, (x % 2 == 0 ? "white" : s.colour()) + "_wool");
        }
    }

    /** A window two blocks high. */
    private static void tall(Canvas c, int x, int y, int z, boolean eastWest) {
        for (int h = y; h <= y + 1; h++) {
            if (eastWest) {
                c.windowX(x, h, z);
            } else {
                c.windowZ(x, h, z);
            }
        }
    }
}
