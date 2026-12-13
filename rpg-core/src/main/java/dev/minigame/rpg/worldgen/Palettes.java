package dev.minigame.rpg.worldgen;

import java.util.List;

/**
 * A handful of building palettes. A kingdom's palette is chosen deterministically from its seed, so
 * each kingdom looks its own way but always looks the same when regenerated. More palettes here means
 * more variety — "lots of options for what they look like" — for free.
 */
public final class Palettes {

    private static final List<Palette> ALL = List.of(
            new Palette("STONE_BRICKS", "POLISHED_ANDESITE", "DARK_OAK_STAIRS", "GOLD_BLOCK"),
            new Palette("DEEPSLATE_BRICKS", "COBBLED_DEEPSLATE", "SPRUCE_STAIRS", "LAPIS_BLOCK"),
            new Palette("SANDSTONE", "SMOOTH_SANDSTONE", "ACACIA_STAIRS", "EMERALD_BLOCK"),
            new Palette("MUD_BRICKS", "PACKED_MUD", "MANGROVE_STAIRS", "AMETHYST_BLOCK"),
            new Palette("PRISMARINE_BRICKS", "DARK_PRISMARINE", "PRISMARINE_STAIRS", "SEA_LANTERN"),
            new Palette("RED_NETHER_BRICKS", "NETHER_BRICKS", "CRIMSON_STAIRS", "GLOWSTONE"));

    private Palettes() {
    }

    public static List<Palette> all() {
        return ALL;
    }

    public static Palette forSeed(long seed) {
        return ALL.get((int) Math.floorMod(seed, ALL.size()));
    }
}
