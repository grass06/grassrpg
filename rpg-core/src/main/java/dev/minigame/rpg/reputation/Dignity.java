package dev.minigame.rpg.reputation;

/**
 * A player's personal honor as an immutable value: a score and the {@link DignityTier} it falls in.
 * Lives on the player profile and is persisted. New players start at {@link #START} (COMMON).
 */
public record Dignity(long score) {

    public static final Dignity START = new Dignity(0);

    public DignityTier tier() {
        return DignityTier.forScore(score);
    }

    public Dignity adjust(long delta) {
        return new Dignity(score + delta);
    }
}
