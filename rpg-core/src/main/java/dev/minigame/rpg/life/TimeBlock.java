package dev.minigame.rpg.life;

import java.util.Objects;

/**
 * A stretch of the day an NPC spends on one {@link Activity} at one place. Hours are 0–23; a block
 * may wrap past midnight (e.g. sleep 22→6), meaning it covers startHour..23 and 0..endHour.
 *
 * @param startHour inclusive start hour (0–23)
 * @param endHour   exclusive end hour (0–24; 24 means "to end of day")
 */
public record TimeBlock(int startHour, int endHour, Activity activity, String place) {

    public TimeBlock {
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(place, "place");
        if (startHour < 0 || startHour > 23) {
            throw new IllegalArgumentException("startHour must be 0-23: " + startHour);
        }
        if (endHour < 1 || endHour > 24) {
            throw new IllegalArgumentException("endHour must be 1-24: " + endHour);
        }
    }

    /** Whether this block covers the given hour, honoring wrap-around past midnight. */
    public boolean covers(int hour) {
        if (startHour < endHour) {
            return hour >= startHour && hour < endHour;
        }
        // wraps midnight, e.g. 22..6
        return hour >= startHour || hour < endHour;
    }
}
