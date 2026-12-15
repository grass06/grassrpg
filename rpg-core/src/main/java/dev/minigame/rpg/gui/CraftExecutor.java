package dev.minigame.rpg.gui;

import dev.minigame.rpg.craft.CraftResult;
import dev.minigame.rpg.craft.CraftingResolver;
import dev.minigame.rpg.craft.Ingredient;
import dev.minigame.rpg.craft.Recipe;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Random;

/**
 * Performs one crafting attempt against a player's inventory — the shared runtime behind both the
 * {@code /rpg craft <id>} command and the {@link CraftingMenu} GUI, so the two never drift. Checks
 * the skill level and inputs, consumes ingredients, produces the (skill-scaled) output and grants
 * XP, messaging the player throughout. Returns whether anything was crafted.
 */
public final class CraftExecutor {

    private CraftExecutor() {
    }

    public static boolean craft(Player player, PlayerProfile profile, Recipe recipe, XpCurve curve, Random rng) {
        int level = profile.skills().get(recipe.skillId()).level(curve);
        if (!CraftingResolver.canCraft(recipe, level)) {
            player.sendRichMessage("<red>Requires <white>" + recipe.skillId() + " level " + recipe.requiredLevel()
                    + "<red> — you're " + level + ".");
            return false;
        }
        PlayerInventory inv = player.getInventory();
        for (Ingredient ing : recipe.inputs()) {
            Material m = Material.matchMaterial(ing.itemId());
            if (m == null) {
                player.sendRichMessage("<red>Recipe is misconfigured (unknown item " + ing.itemId() + ").");
                return false;
            }
            if (!inv.containsAtLeast(new ItemStack(m), ing.amount())) {
                player.sendRichMessage("<red>You need <white>" + ing.amount() + "x " + shortItem(ing.itemId()) + "<red>.");
                return false;
            }
        }
        for (Ingredient ing : recipe.inputs()) {
            inv.removeItem(new ItemStack(Material.matchMaterial(ing.itemId()), ing.amount()));
        }
        CraftResult result = CraftingResolver.resolve(recipe, level, rng);
        Material out = Material.matchMaterial(result.outputItemId());
        if (out != null) {
            give(player, new ItemStack(out, result.amount()));
        }
        LevelUp up = profile.skills().addXp(recipe.skillId(), result.xp(), curve);
        player.sendRichMessage("<green>Crafted <white>" + result.amount() + "x " + shortItem(result.outputItemId())
                + "<green> (quality " + result.quality() + "/5, +" + result.xp() + " xp).");
        if (up.leveledUp()) {
            player.sendRichMessage("<gold>" + recipe.skillId() + " leveled up to <yellow>" + up.toLevel() + "<gold>!");
        }
        return true;
    }

    public static String shortItem(String itemId) {
        int colon = itemId.indexOf(':');
        return colon >= 0 ? itemId.substring(colon + 1) : itemId;
    }

    /** Puts an item in the player's inventory, or at their feet if it's full. */
    private static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }
}
