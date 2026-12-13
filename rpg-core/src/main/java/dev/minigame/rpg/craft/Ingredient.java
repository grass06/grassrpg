package dev.minigame.rpg.craft;

/**
 * One input to a recipe: an item (by namespaced id, e.g. "minecraft:wheat") and how many are needed.
 * Item ids are kept as strings so the crafting logic stays pure and testable; the runtime maps them
 * to Bukkit materials when consuming from an inventory.
 */
public record Ingredient(String itemId, int amount) {

    public Ingredient {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("itemId is required");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
    }
}
