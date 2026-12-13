package dev.minigame.rpg.reputation;

/**
 * Bands of standing a player can hold with a faction, from {@link #HATED} to {@link #REVERED}. Each
 * tier owns a lower score threshold; {@link #forScore(int)} maps a raw score to its tier. Scores are
 * clamped to [{@link #MIN_SCORE}, {@link #MAX_SCORE}].
 */
public enum ReputationTier {
    HATED(-1000),
    HOSTILE(-500),
    NEUTRAL(0),
    LIKED(250),
    TRUSTED(600),
    REVERED(1000);

    public static final int MIN_SCORE = -1000;
    public static final int MAX_SCORE = 1000;

    private final int minScore;

    ReputationTier(int minScore) {
        this.minScore = minScore;
    }

    public int minScore() {
        return minScore;
    }

    public static ReputationTier forScore(int score) {
        ReputationTier result = HATED;
        for (ReputationTier tier : values()) {
            if (score >= tier.minScore) {
                result = tier;
            }
        }
        return result;
    }

    public static int clamp(int score) {
        return Math.max(MIN_SCORE, Math.min(MAX_SCORE, score));
    }
}
