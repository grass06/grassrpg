package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Appraiser;
import dev.minigame.rpg.economy.Appraiser.CraftRule;
import dev.minigame.rpg.economy.Appraiser.Option;
import dev.minigame.rpg.economy.Market;
import dev.minigame.rpg.economy.Money;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.StonecuttingRecipe;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Lists every item in the game on the market, so merchants buy anything a player brings. Prices come
 * from {@link Appraiser}, fed with the recipes this server actually has.
 */
final class ItemPrices {

    private ItemPrices() {
    }

    /** Registers every item {@code market} doesn't already price; returns how many were added. */
    static int registerAll(Market market) {
        List<String> items = new ArrayList<>();
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && !m.isAir() && !market.has(id(m))) {
                items.add(id(m));
            }
        }
        Map<String, Long> values = Appraiser.appraise(items, rules(), ItemPrices::byRarity);
        values.forEach((item, copper) -> market.register(item, Money.ofCopper(copper)));
        return values.size();
    }

    static String id(Material m) {
        return m.getKey().toString();
    }

    private static long byRarity(String itemId) {
        Material m = Material.matchMaterial(itemId);
        if (m == null) {
            return 1;
        }
        var rarity = new ItemStack(m).getData(io.papermc.paper.datacomponent.DataComponentTypes.RARITY);
        return switch (rarity == null ? org.bukkit.inventory.ItemRarity.COMMON : rarity) {
            case COMMON -> 2;
            case UNCOMMON -> 50;
            case RARE -> 200;
            case EPIC -> 1000;
        };
    }

    private static List<CraftRule> rules() {
        List<CraftRule> rules = new ArrayList<>();
        for (Iterator<Recipe> it = Bukkit.recipeIterator(); it.hasNext(); ) {
            Recipe recipe = it.next();
            List<RecipeChoice> slots = slots(recipe);
            ItemStack result = recipe.getResult();
            if (slots.isEmpty() || result.isEmpty()) {
                continue; // special recipes (dyeing, repairing, trims...) make nothing new
            }
            rules.add(new CraftRule(id(result.getType()), result.getAmount(),
                    slots.stream().map(ItemPrices::options).toList()));
        }
        return rules;
    }

    private static List<RecipeChoice> slots(Recipe recipe) {
        List<RecipeChoice> slots = new ArrayList<>();
        switch (recipe) {
            case ShapedRecipe r -> {
                Map<Character, RecipeChoice> choices = r.getChoiceMap();
                for (String row : r.getShape()) {
                    for (char c : row.toCharArray()) {
                        slots.add(choices.get(c));
                    }
                }
            }
            case ShapelessRecipe r -> slots.addAll(r.getChoiceList());
            case CookingRecipe<?> r -> slots.add(r.getInputChoice());
            case StonecuttingRecipe r -> slots.add(r.getInputChoice());
            case SmithingTransformRecipe r -> {
                slots.add(r.getTemplate());
                slots.add(r.getBase());
                slots.add(r.getAddition());
            }
            default -> {
            }
        }
        slots.removeIf(c -> c == null || c == RecipeChoice.empty());
        return slots;
    }

    private static List<Option> options(RecipeChoice choice) {
        List<Material> materials = switch (choice) {
            case RecipeChoice.MaterialChoice c -> c.getChoices();
            case RecipeChoice.ExactChoice c -> c.getChoices().stream().map(ItemStack::getType).toList();
            case RecipeChoice.ItemTypeChoice c -> c.itemTypes().resolve(Registry.ITEM).stream()
                    .map(ItemType::asMaterial).filter(java.util.Objects::nonNull).toList();
            default -> List.of(choice.getItemStack().getType());
        };
        return materials.stream().map(m -> {
            Material left = m.getCraftingRemainingItem();
            return new Option(id(m), left == null ? null : id(left));
        }).toList();
    }
}
