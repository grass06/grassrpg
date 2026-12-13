package dev.minigame.rpg.combat;

/**
 * Tracks how a fight is going for the player and tunes a training dummy to match. Callers feed a
 * normalized performance sample after each exchange — 0 means the player is losing badly, 1 means
 * they're dominating — and this smooths those into a difficulty in [0, 1] via an exponential moving
 * average. Difficulty then drives the dummy's effective health, damage mitigation and dodge chance,
 * so a beginner faces an easy dummy and an expert faces a tough one without anyone touching a slider.
 */
public final class AdaptiveDifficulty {

    /** How strongly each new sample pulls the difficulty. Higher = reacts faster, less smoothing. */
    private static final double ALPHA = 0.15;
    private static final double START = 0.5;

    private double difficulty = START;

    /** Feeds one performance sample (clamped to [0,1]) and updates the smoothed difficulty. */
    public void record(double performanceSample) {
        double s = clamp01(performanceSample);
        difficulty = clamp01(difficulty + ALPHA * (s - difficulty));
    }

    /** Current difficulty in [0, 1]. */
    public double difficulty() {
        return difficulty;
    }

    /** Dummy max-health multiplier: 0.5× at easiest, up to 3× at hardest. */
    public double healthMultiplier() {
        return 0.5 + difficulty * 2.5;
    }

    /** Fraction of incoming damage the dummy shrugs off: 0 at easiest, up to 0.5 at hardest. */
    public double mitigation() {
        return difficulty * 0.5;
    }

    /** Chance the dummy dodges a hit entirely: 0 at easiest, up to 0.5 at hardest. */
    public double dodgeChance() {
        return difficulty * 0.5;
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
