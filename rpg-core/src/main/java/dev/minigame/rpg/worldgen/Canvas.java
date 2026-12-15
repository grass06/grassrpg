package dev.minigame.rpg.worldgen;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A building being drawn, as block states by position. Everything is drawn with its front to the
 * north (z 0) and turned to face its street when it is placed. Plots are cleared before building, so
 * "air" simply means nothing is there.
 */
final class Canvas {

    static final String AIR = "air";

    private final Map<Pos, String> blocks = new LinkedHashMap<>();
    private final Map<Pos, String> signs = new LinkedHashMap<>();

    void set(int x, int y, int z, String block) {
        if (block.equals(AIR)) {
            blocks.remove(new Pos(x, y, z));
        } else {
            blocks.put(new Pos(x, y, z), block);
        }
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    set(x, y, z, block);
                }
            }
        }
    }

    /** The four walls of a box, without floor or ceiling. */
    void walls(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        fill(x1, y1, z1, x2, y2, z1, block);
        fill(x1, y1, z2, x2, y2, z2, block);
        fill(x1, y1, z1, x1, y2, z2, block);
        fill(x2, y1, z1, x2, y2, z2, block);
    }

    /** Glass in a wall running east-west. */
    void windowX(int x, int y, int z) {
        set(x, y, z, "glass_pane[east=true,west=true]");
    }

    /** Glass in a wall running north-south. */
    void windowZ(int x, int y, int z) {
        set(x, y, z, "glass_pane[north=true,south=true]");
    }

    void door(int x, int z, String wood) {
        set(x, 0, z, wood + "_door[half=lower,facing=south]");
        set(x, 1, z, wood + "_door[half=upper,facing=south]");
    }

    /** A bed with its pillow towards the back. */
    void bed(int x, int z, int y, String colour) {
        set(x, y, z, colour + "_bed[part=foot,facing=south]");
        set(x, y, z + 1, colour + "_bed[part=head,facing=south]");
    }

    void sign(int x, int y, int z, String wood, String text) {
        set(x, y, z, wood + "_wall_sign[facing=north]");
        signs.put(new Pos(x, y, z), text);
    }

    void lamp(int x, int z, String wood) {
        fill(x, 0, z, x, 2, z, wood + "_fence");
        set(x, 3, z, "lantern");
    }

    /**
     * A pitched roof over the walls x1..x2, z1..z2 that end just below {@code y}, sticking out one
     * block all round. The ridge runs front to back, or side to side if {@code sideways}. The
     * triangles left open at both ends are closed with {@code gable}.
     */
    void roof(int x1, int z1, int x2, int z2, int y, boolean sideways, String trim, String gable) {
        int lo = (sideways ? z1 : x1) - 1;
        int hi = (sideways ? z2 : x2) + 1;
        int from = sideways ? x1 : z1;
        int to = sideways ? x2 : z2;
        for (int i = 0; lo + i <= hi - i; i++) {
            int a = lo + i;
            int b = hi - i;
            int h = y - 1 + i;
            for (int t = from - 1; t <= to + 1; t++) {
                if (a == b) {
                    put(sideways, t, h, a, trim + "_slab[type=bottom]");
                } else {
                    put(sideways, t, h, a, trim + "_stairs[half=bottom,facing=" + (sideways ? "south" : "east") + "]");
                    put(sideways, t, h, b, trim + "_stairs[half=bottom,facing=" + (sideways ? "north" : "west") + "]");
                }
            }
            for (int c = a + 1; i > 0 && c < b; c++) {
                put(sideways, from, h, c, gable);
                put(sideways, to, h, c, gable);
            }
        }
    }

    private void put(boolean sideways, int along, int y, int across, String block) {
        if (sideways) {
            set(along, y, across, block);
        } else {
            set(across, y, along, block);
        }
    }

    /** A four-sided pointed roof over x1..x2, z1..z2, starting at {@code y}. */
    void spire(int x1, int z1, int x2, int z2, int y, String trim) {
        for (int i = 0; x1 + i <= x2 - i && z1 + i <= z2 - i; i++) {
            int a = x1 + i;
            int b = x2 - i;
            int c = z1 + i;
            int d = z2 - i;
            if (a == b && c == d) {
                set(a, y + i, c, trim + "_slab[type=bottom]");
                return;
            }
            fill(a, y + i, c, b, y + i, c, trim + "_stairs[facing=south]");
            fill(a, y + i, d, b, y + i, d, trim + "_stairs[facing=north]");
            fill(a, y + i, c + 1, a, y + i, d - 1, trim + "_stairs[facing=east]");
            fill(b, y + i, c + 1, b, y + i, d - 1, trim + "_stairs[facing=west]");
        }
    }

    /** Battlements along the edge of a box: a block on every other spot. */
    void battlements(int x1, int z1, int x2, int z2, int y, String block) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                if ((x == x1 || x == x2 || z == z1 || z == z2) && Math.floorMod(x - x1 + z - z1, 2) == 0) {
                    set(x, y, z, block);
                }
            }
        }
    }

    String at(int x, int y, int z) {
        return blocks.get(new Pos(x, y, z));
    }

    Map<Pos, String> signs() {
        signs.keySet().retainAll(blocks.keySet());
        return signs;
    }

    /** The finished blocks, with fences joined up to their neighbours. */
    Map<Pos, String> blocks() {
        blocks.replaceAll((p, block) -> {
            if (!block.endsWith("_fence")) {
                return block;
            }
            return block + "[north=" + fence(p.x(), p.y(), p.z() - 1) + ",south=" + fence(p.x(), p.y(), p.z() + 1)
                    + ",west=" + fence(p.x() - 1, p.y(), p.z()) + ",east=" + fence(p.x() + 1, p.y(), p.z()) + "]";
        });
        return blocks;
    }

    private boolean fence(int x, int y, int z) {
        String b = at(x, y, z);
        return b != null && b.contains("_fence") && !b.contains("_gate");
    }
}
