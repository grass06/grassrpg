package dev.minigame.rpg.worldgen;

import java.util.List;

/**
 * Everything a kingdom builds its cities from, as Minecraft block ids. Chosen by the kingdom's
 * {@link Palette}, so all its cities look related and other kingdoms' don't.
 *
 * @param stone      castle and city walls, foundations; {@code stoneTrim} names its stairs and slabs
 * @param floor      paving inside the castle
 * @param wood       wood family for planks, doors, fences and beams
 * @param plaster    house walls between the beams
 * @param roof       prefix of the roof stairs and slabs
 * @param colour     dye colour of awnings, banners, carpets and beds
 * @param street     paving stones, mixed at random
 */
public record Style(String stone, String stoneTrim, String floor, String wood, String plaster, String roof,
                    String colour, List<String> street) {

    public static Style of(Palette palette) {
        return switch (palette.wall()) {
            case "DEEPSLATE_BRICKS" -> new Style("deepslate_bricks", "deepslate_brick", "polished_deepslate", "spruce",
                    "white_terracotta", "deepslate_tile", "blue", List.of("cobbled_deepslate", "tuff", "polished_deepslate"));
            case "SANDSTONE" -> new Style("cut_sandstone", "sandstone", "smooth_sandstone", "acacia",
                    "smooth_sandstone", "brick", "orange", List.of("smooth_sandstone", "cut_sandstone", "sandstone"));
            case "MUD_BRICKS" -> new Style("mud_bricks", "mud_brick", "packed_mud", "mangrove",
                    "packed_mud", "mangrove", "green", List.of("packed_mud", "mud_bricks", "coarse_dirt"));
            case "PRISMARINE_BRICKS" -> new Style("prismarine_bricks", "prismarine_brick", "polished_andesite", "warped",
                    "polished_diorite", "dark_prismarine", "cyan", List.of("andesite", "polished_andesite", "stone"));
            case "RED_NETHER_BRICKS" -> new Style("red_nether_bricks", "red_nether_brick", "polished_blackstone", "crimson",
                    "white_terracotta", "crimson", "black", List.of("blackstone", "polished_blackstone", "nether_bricks"));
            default -> new Style("stone_bricks", "stone_brick", "polished_andesite", "dark_oak",
                    "calcite", "dark_oak", "red", List.of("cobblestone", "andesite", "stone_bricks"));
        };
    }

    public String planks() {
        return wood + "_planks";
    }

    /** A bare beam lying along {@code axis} (x, y or z). */
    public String beam(String axis) {
        return "stripped_" + wood + (wood.equals("crimson") || wood.equals("warped") ? "_stem" : "_log") + "[axis=" + axis + "]";
    }
}
