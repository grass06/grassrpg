package dev.minigame.rpg.skill;

/**
 * The default XP curve: the cost to gain a level grows polynomially, so early levels come quickly
 * (beginner-friendly) and later ones take real investment. The per-level step from {@code L} to
 * {@code L+1} is {@code round(base * L^growth)}; cumulative totals are precomputed once.
 *
 * <p>With the defaults (base 50, growth 1.5) level 2 costs 50 XP and the curve climbs smoothly to
 * level 100.
 */
public final class StandardXpCurve implements XpCurve {

    private final int maxLevel;
    private final long[] cumulative; // index = level; cumulative[1] = 0

    public StandardXpCurve() {
        this(100, 50, 1.5);
    }

    public StandardXpCurve(int maxLevel, long base, double growth) {
        if (maxLevel < 1) {
            throw new IllegalArgumentException("maxLevel must be >= 1");
        }
        if (base < 1) {
            throw new IllegalArgumentException("base must be >= 1");
        }
        this.maxLevel = maxLevel;
        this.cumulative = new long[maxLevel + 1];
        cumulative[1] = 0L;
        for (int level = 2; level <= maxLevel; level++) {
            long step = Math.max(1L, Math.round(base * Math.pow(level - 1, growth)));
            cumulative[level] = Math.addExact(cumulative[level - 1], step);
        }
    }

    @Override
    public int maxLevel() {
        return maxLevel;
    }

    @Override
    public long totalXpForLevel(int level) {
        if (level < 1 || level > maxLevel) {
            throw new IllegalArgumentException("level out of range [1, " + maxLevel + "]: " + level);
        }
        return cumulative[level];
    }
}
