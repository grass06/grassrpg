package dev.minigame.rpg.craft;

import java.util.Random;

/**
 * Turns "this crafter attempts this recipe" into a result. Deliberately beginner-friendly: once the
 * level requirement is met the craft always succeeds, so a newcomer is never blocked by RNG. Skill
 * then adds upside — a rising chance of bonus output and a higher quality tier — so investing in a
 * profession pays off without punishing beginners.
 */
public final class CraftingResolver {

    private static final double BONUS_PER_LEVEL = 0.01; // +1% bonus-output chance per level over the requirement
    private static final double MAX_BONUS_CHANCE = 0.5;
    private static final int LEVELS_PER_QUALITY = 25;
    private static final int MAX_QUALITY = 5;

    private CraftingResolver() {
    }

    public static boolean canCraft(Recipe recipe, int skillLevel) {
        return skillLevel >= recipe.requiredLevel();
    }

    /** Chance of one extra output item, growing with skill above the requirement, capped at 50%. */
    public static double bonusChance(int skillLevel, int requiredLevel) {
        int over = Math.max(0, skillLevel - requiredLevel);
        return Math.min(MAX_BONUS_CHANCE, over * BONUS_PER_LEVEL);
    }

    /** Quality tier 1–5, one tier per {@value #LEVELS_PER_QUALITY} levels. */
    public static int quality(int skillLevel) {
        return Math.max(1, Math.min(MAX_QUALITY, 1 + skillLevel / LEVELS_PER_QUALITY));
    }

    public static CraftResult resolve(Recipe recipe, int skillLevel, Random rng) {
        if (!canCraft(recipe, skillLevel)) {
            return CraftResult.failure();
        }
        int amount = recipe.baseOutput();
        if (rng.nextDouble() < bonusChance(skillLevel, recipe.requiredLevel())) {
            amount += 1;
        }
        return new CraftResult(true, recipe.outputItemId(), amount, quality(skillLevel), recipe.xp());
    }
}
