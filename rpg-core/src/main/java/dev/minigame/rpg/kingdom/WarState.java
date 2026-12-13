package dev.minigame.rpg.kingdom;

/**
 * The lifecycle of a war between two kingdoms. A war is {@link #DECLARED} when one side declares it,
 * becomes {@link #ACTIVE} once it begins, and finishes as {@link #ENDED} with an outcome. It only
 * ever moves forward through these states.
 */
public enum WarState {
    DECLARED,
    ACTIVE,
    ENDED
}
