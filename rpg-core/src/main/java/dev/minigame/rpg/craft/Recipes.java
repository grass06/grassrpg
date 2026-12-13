package dev.minigame.rpg.craft;

import dev.minigame.rpg.job.Jobs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The recipes that exist, keyed by id and grouped by the skill they train. A starter set per
 * production job; more arrive as the economy project fills out. Each job's skill-based crafting GUI
 * (resource pack) will list the recipes {@link #forSkill} returns.
 */
public final class Recipes {

    public static final Recipe BREAD = new Recipe("bread", Jobs.BAKER.skillId(), 1,
            List.of(new Ingredient("minecraft:wheat", 3)), "minecraft:bread", 1, 15);

    public static final Recipe COOKIE = new Recipe("cookie", Jobs.BAKER.skillId(), 5,
            List.of(new Ingredient("minecraft:wheat", 2), new Ingredient("minecraft:cocoa_beans", 1)), "minecraft:cookie", 8, 22);

    public static final Recipe PUMPKIN_PIE = new Recipe("pumpkin_pie", Jobs.BAKER.skillId(), 12,
            List.of(new Ingredient("minecraft:pumpkin", 1), new Ingredient("minecraft:sugar", 1), new Ingredient("minecraft:egg", 1)), "minecraft:pumpkin_pie", 1, 30);

    public static final Recipe CAKE = new Recipe("cake", Jobs.BAKER.skillId(), 25,
            List.of(new Ingredient("minecraft:wheat", 3), new Ingredient("minecraft:sugar", 2), new Ingredient("minecraft:egg", 1)), "minecraft:cake", 1, 55);

    public static final Recipe COOKED_BEEF = new Recipe("cooked_beef", Jobs.COOK.skillId(), 1,
            List.of(new Ingredient("minecraft:beef", 1)), "minecraft:cooked_beef", 1, 12);

    public static final Recipe COOKED_CHICKEN = new Recipe("cooked_chicken", Jobs.COOK.skillId(), 3,
            List.of(new Ingredient("minecraft:chicken", 1)), "minecraft:cooked_chicken", 1, 14);

    public static final Recipe BAKED_POTATO = new Recipe("baked_potato", Jobs.COOK.skillId(), 6,
            List.of(new Ingredient("minecraft:potato", 2)), "minecraft:baked_potato", 2, 16);

    public static final Recipe MUSHROOM_STEW = new Recipe("mushroom_stew", Jobs.COOK.skillId(), 12,
            List.of(new Ingredient("minecraft:red_mushroom", 1), new Ingredient("minecraft:brown_mushroom", 1), new Ingredient("minecraft:bowl", 1)), "minecraft:mushroom_stew", 1, 26);

    public static final Recipe GOLDEN_CARROT = new Recipe("golden_carrot", Jobs.COOK.skillId(), 20,
            List.of(new Ingredient("minecraft:carrot", 1), new Ingredient("minecraft:gold_nugget", 8)), "minecraft:golden_carrot", 1, 35);

    public static final Recipe SHEARS = new Recipe("shears", Jobs.BLACKSMITH.skillId(), 1,
            List.of(new Ingredient("minecraft:iron_ingot", 2)), "minecraft:shears", 1, 18);

    public static final Recipe BUCKET = new Recipe("bucket", Jobs.BLACKSMITH.skillId(), 4,
            List.of(new Ingredient("minecraft:iron_ingot", 3)), "minecraft:bucket", 1, 24);

    public static final Recipe IRON_PICKAXE = new Recipe("iron_pickaxe", Jobs.BLACKSMITH.skillId(), 8,
            List.of(new Ingredient("minecraft:iron_ingot", 3), new Ingredient("minecraft:stick", 2)), "minecraft:iron_pickaxe", 1, 32);

    public static final Recipe IRON_SWORD = new Recipe("iron_sword", Jobs.BLACKSMITH.skillId(), 10,
            List.of(new Ingredient("minecraft:iron_ingot", 2), new Ingredient("minecraft:stick", 1)), "minecraft:iron_sword", 1, 40);

    public static final Recipe IRON_HELMET = new Recipe("iron_helmet", Jobs.BLACKSMITH.skillId(), 15,
            List.of(new Ingredient("minecraft:iron_ingot", 5)), "minecraft:iron_helmet", 1, 52);

    public static final Recipe IRON_CHESTPLATE = new Recipe("iron_chestplate", Jobs.BLACKSMITH.skillId(), 25,
            List.of(new Ingredient("minecraft:iron_ingot", 8)), "minecraft:iron_chestplate", 1, 80);

    public static final Recipe OAK_PLANKS = new Recipe("oak_planks", Jobs.CARPENTER.skillId(), 1,
            List.of(new Ingredient("minecraft:oak_log", 1)), "minecraft:oak_planks", 4, 8);

    public static final Recipe CRAFTING_TABLE = new Recipe("crafting_table", Jobs.CARPENTER.skillId(), 3,
            List.of(new Ingredient("minecraft:oak_planks", 4)), "minecraft:crafting_table", 1, 14);

    public static final Recipe CHEST = new Recipe("chest", Jobs.CARPENTER.skillId(), 6,
            List.of(new Ingredient("minecraft:oak_planks", 8)), "minecraft:chest", 1, 22);

    public static final Recipe BARREL = new Recipe("barrel", Jobs.CARPENTER.skillId(), 12,
            List.of(new Ingredient("minecraft:oak_planks", 6), new Ingredient("minecraft:stick", 2)), "minecraft:barrel", 1, 30);

    public static final Recipe LADDER = new Recipe("ladder", Jobs.CARPENTER.skillId(), 18,
            List.of(new Ingredient("minecraft:stick", 7)), "minecraft:ladder", 3, 34);

    public static final Recipe WHITE_WOOL = new Recipe("white_wool", Jobs.TAILOR.skillId(), 1,
            List.of(new Ingredient("minecraft:string", 4)), "minecraft:white_wool", 1, 10);

    public static final Recipe LEATHER_HELMET = new Recipe("leather_helmet", Jobs.TAILOR.skillId(), 3,
            List.of(new Ingredient("minecraft:leather", 5)), "minecraft:leather_helmet", 1, 18);

    public static final Recipe LEATHER_BOOTS = new Recipe("leather_boots", Jobs.TAILOR.skillId(), 6,
            List.of(new Ingredient("minecraft:leather", 4)), "minecraft:leather_boots", 1, 22);

    public static final Recipe WHITE_BED = new Recipe("white_bed", Jobs.TAILOR.skillId(), 10,
            List.of(new Ingredient("minecraft:white_wool", 3), new Ingredient("minecraft:oak_planks", 3)), "minecraft:white_bed", 1, 34);

    public static final Recipe LEATHER_CHESTPLATE = new Recipe("leather_chestplate", Jobs.TAILOR.skillId(), 16,
            List.of(new Ingredient("minecraft:leather", 8)), "minecraft:leather_chestplate", 1, 46);

    private static final Map<String, Recipe> BY_ID = new LinkedHashMap<>();

    static {
        register(BREAD);
        register(COOKIE);
        register(PUMPKIN_PIE);
        register(CAKE);
        register(COOKED_BEEF);
        register(COOKED_CHICKEN);
        register(BAKED_POTATO);
        register(MUSHROOM_STEW);
        register(GOLDEN_CARROT);
        register(SHEARS);
        register(BUCKET);
        register(IRON_PICKAXE);
        register(IRON_SWORD);
        register(IRON_HELMET);
        register(IRON_CHESTPLATE);
        register(OAK_PLANKS);
        register(CRAFTING_TABLE);
        register(CHEST);
        register(BARREL);
        register(LADDER);
        register(WHITE_WOOL);
        register(LEATHER_HELMET);
        register(LEATHER_BOOTS);
        register(WHITE_BED);
        register(LEATHER_CHESTPLATE);
    }

    private Recipes() {
    }

    private static void register(Recipe recipe) {
        BY_ID.put(recipe.id(), recipe);
    }

    public static Optional<Recipe> byId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id.toLowerCase(Locale.ROOT)));
    }

    /** All recipes that train a given skill (i.e. belong to that job). */
    public static List<Recipe> forSkill(String skillId) {
        List<Recipe> out = new ArrayList<>();
        for (Recipe r : BY_ID.values()) {
            if (r.skillId().equals(skillId)) {
                out.add(r);
            }
        }
        return out;
    }

    public static Iterable<Recipe> all() {
        return BY_ID.values();
    }
}
