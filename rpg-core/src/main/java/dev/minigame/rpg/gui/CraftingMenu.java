package dev.minigame.rpg.gui;

import dev.minigame.rpg.craft.CraftingResolver;
import dev.minigame.rpg.craft.Ingredient;
import dev.minigame.rpg.craft.Recipe;
import dev.minigame.rpg.craft.Recipes;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.skill.XpCurve;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The skill-based crafting screen for a production job: each recipe the job can train is shown as its
 * result item, with lore for the level requirement, ingredients and the quality the player's current
 * skill would yield. Clicking a recipe crafts it via {@link CraftExecutor} and refreshes the screen.
 * The window title is the job's {@link GuiFont} glyph so the resource pack draws a custom background.
 *
 * <p>Implements {@link RpgMenu} (an {@link InventoryHolder}) so {@link GuiListener} can recognise our inventory and route
 * clicks here; the GUI is non-interactive except for the recipe slots (the listener cancels drags and
 * item movement so nothing can be stolen).
 */
public final class CraftingMenu implements RpgMenu {

    private static final int[] RECIPE_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    private final PlayerProfile profile;
    private final XpCurve curve;
    private final String skillId;
    private final List<Recipe> recipes;
    private final Map<Integer, Recipe> slotToRecipe = new HashMap<>();
    private final Inventory inventory;
    private final Random rng = new Random();

    public CraftingMenu(PlayerProfile profile, XpCurve curve, String skillId) {
        this.profile = profile;
        this.curve = curve;
        this.skillId = skillId;
        this.recipes = new ArrayList<>(Recipes.forSkill(skillId));
        this.inventory = Bukkit.createInventory(this, 27, GuiFont.craftingTitle(skillId));
        populate();
    }

    private void populate() {
        inventory.clear();
        slotToRecipe.clear();
        ItemStack filler = pane();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
        int level = currentLevel();
        for (int i = 0; i < recipes.size() && i < RECIPE_SLOTS.length; i++) {
            Recipe recipe = recipes.get(i);
            int slot = RECIPE_SLOTS[i];
            inventory.setItem(slot, icon(recipe, level));
            slotToRecipe.put(slot, recipe);
        }
    }

    private int currentLevel() {
        return profile.skills().get(skillId).level(curve);
    }

    private ItemStack icon(Recipe recipe, int level) {
        Material mat = Material.matchMaterial(recipe.outputItemId());
        ItemStack icon = new ItemStack(mat != null ? mat : Material.PAPER);
        boolean unlocked = CraftingResolver.canCraft(recipe, level);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(Component.text(pretty(recipe.id()))
                .color(unlocked ? NamedTextColor.GOLD : NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(line("Trains " + recipe.skillId(), NamedTextColor.GRAY));
        lore.add(line(unlocked ? "Requires level " + recipe.requiredLevel() + " ✓"
                : "Requires level " + recipe.requiredLevel() + " (you are " + level + ")",
                unlocked ? NamedTextColor.GREEN : NamedTextColor.RED));
        for (Ingredient ing : recipe.inputs()) {
            lore.add(line(" • " + ing.amount() + "x " + CraftExecutor.shortItem(ing.itemId()), NamedTextColor.DARK_GRAY));
        }
        if (unlocked) {
            lore.add(line("Quality at your skill: " + CraftingResolver.quality(level) + "/5", NamedTextColor.AQUA));
            lore.add(line("Click to craft", NamedTextColor.YELLOW));
        } else {
            lore.add(line("Locked", NamedTextColor.RED));
        }
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text).color(color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack pane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.text(" "));
        pane.setItemMeta(meta);
        return pane;
    }

    private static String pretty(String id) {
        String s = id.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    /** Route a click on {@code rawSlot} to a craft attempt; refreshes the screen afterwards. */
    @Override
    public void handleClick(int rawSlot, ClickType click, Player player) {
        Recipe recipe = slotToRecipe.get(rawSlot);
        if (recipe == null) {
            return;
        }
        CraftExecutor.craft(player, profile, recipe, curve, rng);
        populate(); // levels/quality may have changed
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
