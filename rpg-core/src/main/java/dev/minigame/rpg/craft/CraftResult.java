package dev.minigame.rpg.craft;

/**
 * The outcome of attempting a recipe: whether it succeeded (the crafter met the level), what came
 * out and how much, a quality tier (1–5, rising with skill) and the XP earned. On failure the item
 * fields are empty and nothing should be produced or consumed.
 */
public record CraftResult(boolean success, String outputItemId, int amount, int quality, long xp) {

    public static CraftResult failure() {
        return new CraftResult(false, null, 0, 0, 0L);
    }
}
