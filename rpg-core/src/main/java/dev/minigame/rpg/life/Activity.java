package dev.minigame.rpg.life;

/**
 * What an NPC is doing in a given hour of the day. Used by {@link DailyRoutine}; the runtime later
 * maps these to places and movement.
 */
public enum Activity {
    SLEEP("asleep"),
    WORK("working"),
    EAT("eating"),
    SOCIALIZE("socialising"),
    HOME("at home"),
    WANDER("wandering");

    private final String label;

    Activity(String label) {
        this.label = label;
    }

    /** A short present-tense label for nameplates ("working", "asleep"). */
    public String label() {
        return label;
    }
}
