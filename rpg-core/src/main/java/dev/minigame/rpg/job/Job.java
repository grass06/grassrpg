package dev.minigame.rpg.job;

/**
 * A profession a player can take up. Each job trains one skill. Production jobs (baker, blacksmith…)
 * will later get skill-based crafting GUIs; combat jobs check skill a different way (project 3).
 */
public record Job(String id, String displayName, String skillId, boolean production) {
}
