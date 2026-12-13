package dev.minigame.rpg.skill;

/**
 * Maps between experience points and levels for a single skill. Level 1 is the start and costs no
 * XP; the cumulative cost rises with each level up to {@link #maxLevel()}.
 */
public interface XpCurve {

    /** The highest reachable level. */
    int maxLevel();

    /**
     * Total XP needed to have reached {@code level}. {@code totalXpForLevel(1)} is always 0.
     *
     * @throws IllegalArgumentException if level is outside {@code [1, maxLevel()]}
     */
    long totalXpForLevel(int level);

    /** The level a given lifetime XP total corresponds to, clamped to {@code [1, maxLevel()]}. */
    default int levelForTotalXp(long totalXp) {
        if (totalXp <= 0) {
            return 1;
        }
        int level = 1;
        for (int l = 2; l <= maxLevel(); l++) {
            if (totalXp >= totalXpForLevel(l)) {
                level = l;
            } else {
                break;
            }
        }
        return level;
    }
}
