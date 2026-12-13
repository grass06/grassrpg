package dev.minigame.rpg.skill;

/**
 * The outcome of adding XP to a skill: the level before and after, and the resulting progress.
 * {@link #leveledUp()} is the common thing callers check so they can celebrate / unlock recipes.
 */
public record LevelUp(String skillId, int fromLevel, int toLevel, SkillProgress progress) {

    public boolean leveledUp() {
        return toLevel > fromLevel;
    }
}
