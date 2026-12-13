package dev.minigame.rpg.job;

/**
 * The baker's core production logic, kept pure so it can be unit-tested and reused by both a command
 * and an NPC. Baking one batch always grants a fixed amount of baking XP; the number of loaves grows
 * with the baker's skill level, so a beginner still succeeds (one loaf) while a master is far more
 * productive. The full skill-based crafting GUI comes with the economy/jobs project.
 */
public final class Baker {

    public static final String SKILL = Jobs.BAKER.skillId();
    private static final long XP_PER_BATCH = 15L;

    private Baker() {
    }

    /** Bakes one batch for a baker of the given skill level. */
    public static BakeResult bake(int bakingLevel) {
        if (bakingLevel < 1) {
            throw new IllegalArgumentException("level must be >= 1: " + bakingLevel);
        }
        int loaves = 1 + (bakingLevel - 1) / 10; // +1 loaf every 10 levels, 1 at the start
        return new BakeResult(loaves, XP_PER_BATCH);
    }

    /** The result of baking a batch: how many loaves and how much XP to award. */
    public record BakeResult(int loaves, long xp) {
    }
}
