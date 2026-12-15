package dev.minigame.rpg.job;

/**
 * A profession a player can take up. Each job trains one skill. Production jobs (baker, blacksmith...)
 * craft; the others fight. A player can have one of each kind at a time.
 */
public record Job(String id, String displayName, String skillId, boolean production) {
}
