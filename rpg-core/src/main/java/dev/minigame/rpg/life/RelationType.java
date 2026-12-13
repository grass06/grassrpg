package dev.minigame.rpg.life;

/**
 * How two NPCs relate. Each type has a counterpart used to keep the graph consistent when a link is
 * added from one side: symmetric types are their own counterpart, while PARENT and CHILD invert.
 */
public enum RelationType {
    SPOUSE,
    PARENT,
    CHILD,
    SIBLING,
    FRIEND,
    RIVAL;

    /** The relation as seen from the other party. */
    public RelationType counterpart() {
        return switch (this) {
            case PARENT -> CHILD;
            case CHILD -> PARENT;
            default -> this; // SPOUSE, SIBLING, FRIEND, RIVAL are symmetric
        };
    }
}
