package dev.minigame.rpg.skill;

/**
 * An immutable snapshot of one skill's lifetime XP. Level and within-level progress are derived on
 * demand from an {@link XpCurve}, so the stored state is just a single number — cheap to persist.
 */
public record SkillProgress(long totalXp) {

    public static final SkillProgress START = new SkillProgress(0L);

    public SkillProgress {
        if (totalXp < 0L) {
            throw new IllegalArgumentException("totalXp must not be negative: " + totalXp);
        }
    }

    public int level(XpCurve curve) {
        return curve.levelForTotalXp(totalXp);
    }

    /** XP earned into the current level (0 at the moment of levelling up). */
    public long xpIntoLevel(XpCurve curve) {
        return totalXp - curve.totalXpForLevel(level(curve));
    }

    /** XP span of the current level, or 0 if already at max level. */
    public long xpForNextLevel(XpCurve curve) {
        int level = level(curve);
        if (level >= curve.maxLevel()) {
            return 0L;
        }
        return curve.totalXpForLevel(level + 1) - curve.totalXpForLevel(level);
    }

    public SkillProgress addXp(long amount) {
        if (amount < 0L) {
            throw new IllegalArgumentException("xp amount must not be negative: " + amount);
        }
        return new SkillProgress(Math.addExact(totalXp, amount));
    }
}
