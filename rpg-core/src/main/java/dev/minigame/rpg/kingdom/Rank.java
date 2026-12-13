package dev.minigame.rpg.kingdom;

/**
 * A member's standing within a kingdom. {@link #FOUNDER} is the owner (exactly one per kingdom);
 * {@link #OFFICER} can act on the kingdom's behalf (claim land, invite); {@link #MEMBER} is a plain
 * citizen.
 */
public enum Rank {
    FOUNDER,
    OFFICER,
    MEMBER
}
