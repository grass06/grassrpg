package dev.minigame.rpg.life;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DailyRoutineTest {

    @Test
    void villagerWorksByDayAndSleepsByNight() {
        DailyRoutine r = Routines.villager("home", "the bakery");
        assertEquals(Activity.WORK, r.activityAt(9).activity());
        assertEquals(Activity.SLEEP, r.activityAt(2).activity());
        assertEquals(Activity.SLEEP, r.activityAt(23).activity(), "sleep wraps past midnight");
        assertEquals(Activity.SOCIALIZE, r.activityAt(21).activity());
    }

    @Test
    void gapsFallBackToWandering() {
        DailyRoutine r = DailyRoutine.builder()
                .block(8, 12, Activity.WORK, "the field")
                .build();
        assertEquals(Activity.WANDER, r.activityAt(15).activity());
    }

    @Test
    void hoursWrapAroundTheClock() {
        DailyRoutine r = Routines.villager("home", "shop");
        assertEquals(r.activityAt(2).activity(), r.activityAt(26).activity());
    }

    @Test
    void minecraftTicksMapToHours() {
        assertEquals(6, Routines.hourFromDaytimeTicks(0));       // dawn
        assertEquals(12, Routines.hourFromDaytimeTicks(6000));   // noon
        assertEquals(0, Routines.hourFromDaytimeTicks(18000));   // midnight
        assertEquals(6, Routines.hourFromDaytimeTicks(24000));   // wraps to dawn
    }

    @Test
    void wrappingBlockCoversBothSidesOfMidnight() {
        TimeBlock sleep = new TimeBlock(22, 6, Activity.SLEEP, "home");
        assertTrue(sleep.covers(23));
        assertTrue(sleep.covers(3));
        assertFalse(sleep.covers(12));
    }
}
