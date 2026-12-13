package dev.minigame.rpg.reputation;

/**
 * Bands of a player's personal honor (dignity), from {@link #DISGRACED} to {@link #NOBLE}. Dignity
 * is how the player carries themselves — earned by keeping their word, fair conduct and deeds, lost
 * by crime and cowardice. {@link #forScore(long)} maps a score to its tier.
 */
public enum DignityTier {
    DISGRACED(Long.MIN_VALUE),
    COMMON(0),
    RESPECTED(100),
    HONORED(300),
    NOBLE(700);

    private final long minScore;

    DignityTier(long minScore) {
        this.minScore = minScore;
    }

    public long minScore() {
        return minScore;
    }

    public static DignityTier forScore(long score) {
        DignityTier result = DISGRACED;
        for (DignityTier tier : values()) {
            if (score >= tier.minScore) {
                result = tier;
            }
        }
        return result;
    }
}
