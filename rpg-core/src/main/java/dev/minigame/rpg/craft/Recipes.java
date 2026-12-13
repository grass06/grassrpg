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

    public static final Recipe COOKED_BEEF = new Recipe("cooked_beef", Jobs.COOK.skillId(), 1,
            List.of(new Ingredient("minecraft:beef", 1)), "minecraft:cooked_beef", 1, 12);

    public static final Recipe GOLDEN_CARROT = new Recipe("golden_carrot", Jobs.COOK.skillId(), 20,
            List.of(new Ingredient("minecraft:carrot", 1), new Ingredient("minecraft:gold_nugget", 8)),
            "minecraft:golden_carrot", 1, 35);

    public static final Recipe IRON_SWORD = new Recipe("iron_sword", Jobs.BLACKSMITH.skillId(), 10,
            List.of(new Ingredient("minecraft:iron_ingot", 2), new Ingredient("minecraft:stick", 1)),
            "minecraft:iron_sword", 1, 40);

    private static final Map<String, Recipe> BY_ID = new LinkedHashMap<>();

    static {
        register(BREAD);
        register(COOKED_BEEF);
        register(GOLDEN_CARROT);
        register(IRON_SWORD);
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
