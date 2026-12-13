package dev.minigame.rpg.kingdom;

/**
 * How a war finished: one side won, or both sides agreed to stop (a truce). Set when a war moves to
 * {@link WarState#ENDED}.
 */
public enum WarOutcome {
    ATTACKER_VICTORY,
    DEFENDER_VICTORY,
    TRUCE
}
