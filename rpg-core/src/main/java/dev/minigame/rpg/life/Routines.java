package dev.minigame.rpg.life;

/**
 * Ready-made daily routines. Runtime code converts Minecraft daytime ticks to an hour (0 ticks =
 * 06:00, 6000 = noon, 18000 = midnight) before calling {@link DailyRoutine#activityAt(int)}.
 */
public final class Routines {

    private Routines() {
    }

    /** Converts Minecraft world daytime (0–23999 ticks) to an hour of day (0–23). */
    public static int hourFromDaytimeTicks(long daytimeTicks) {
        long t = Math.floorMod(daytimeTicks, 24000L);
        // Minecraft: 0 ticks is 06:00. Each hour is 1000 ticks.
        return (int) Math.floorMod(6 + t / 1000, 24);
    }

    /** Someone who never leaves their post. */
    public static DailyRoutine post(String workplace) {
        return DailyRoutine.builder().block(0, 24, Activity.WORK, workplace).build();
    }

    /** A typical working villager: sleeps at night, works the day, with meals and an evening in the tavern. */
    public static DailyRoutine villager(String home, String workplace) {
        return DailyRoutine.builder()
                .block(22, 6, Activity.SLEEP, home)
                .block(6, 7, Activity.EAT, home)
                .block(7, 12, Activity.WORK, workplace)
                .block(12, 13, Activity.EAT, home)
                .block(13, 18, Activity.WORK, workplace)
                .block(18, 20, Activity.EAT, home)
                .block(20, 22, Activity.SOCIALIZE, Anchors.TAVERN)
                .build();
    }
}
