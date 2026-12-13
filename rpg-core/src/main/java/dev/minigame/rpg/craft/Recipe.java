package dev.minigame.rpg.craft;

import java.util.List;

/**
 * A production-job recipe: inputs, an output, which skill it trains and the minimum level to attempt
 * it, plus the XP it grants. A beginner who meets the level requirement always succeeds; higher skill
 * yields bonus output and better quality (see {@link CraftingResolver}).
 */
public record Recipe(String id, String skillId, int requiredLevel,
                     List<Ingredient> inputs, String outputItemId, int baseOutput, long xp) {

    public Recipe {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id is required");
        }
        if (skillId == null || skillId.isBlank()) {
            throw new IllegalArgumentException("skillId is required");
        }
        if (requiredLevel < 1) {
            throw new IllegalArgumentException("requiredLevel must be >= 1");
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("a recipe needs at least one input");
        }
        if (outputItemId == null || outputItemId.isBlank()) {
            throw new IllegalArgumentException("outputItemId is required");
        }
        if (baseOutput <= 0) {
            throw new IllegalArgumentException("baseOutput must be positive");
        }
        if (xp < 0) {
            throw new IllegalArgumentException("xp must be >= 0");
        }
        inputs = List.copyOf(inputs);
    }
}
