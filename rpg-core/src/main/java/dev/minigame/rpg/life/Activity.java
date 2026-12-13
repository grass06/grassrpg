package dev.minigame.rpg.life;

/**
 * What an NPC is doing in a given hour of the day. Used by {@link DailyRoutine}; the runtime later
 * maps these to places and movement.
 */
public enum Activity {
    SLEEP,
    WORK,
    EAT,
    SOCIALIZE,
    HOME,
    WANDER
}
