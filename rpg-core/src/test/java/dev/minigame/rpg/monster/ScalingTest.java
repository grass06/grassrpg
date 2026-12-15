package dev.minigame.rpg.monster;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ScalingTest {

    @Test
    void theWildsGrowHarderWithDistanceUpToTheLimit() {
        assertEquals(1, Scaling.level(-20, 40));
        assertEquals(1, Scaling.level(39, 40));
        assertEquals(6, Scaling.level(200, 40));
        assertEquals(Scaling.MAX_LEVEL, Scaling.level(1e7, 40));
    }

    @Test
    void levelOneIsPlainMinecraft() {
        assertEquals(1, Scaling.health(1));
        assertEquals(1, Scaling.damage(1, false));
        assertEquals(1, Scaling.damage(1, true));
    }

    @Test
    void evenTheStrongestCreeperIsNotMuchWorse() {
        assertTrue(Scaling.damage(Scaling.MAX_LEVEL, true) < 1.7);
        assertTrue(Scaling.damage(Scaling.MAX_LEVEL, false) > 2.5);
    }

    @Test
    void strongerMonstersPayMoreAndWeakOnesLessToTheStrong() {
        assertTrue(Scaling.xp(20, 1) > Scaling.xp(5, 1));
        assertTrue(Scaling.coins(20, 1) > Scaling.coins(5, 1));
        assertEquals(1, Scaling.worth(10, 1));
        assertEquals(1, Scaling.worth(5, 40));
        assertEquals(0.1, Scaling.worth(60, 1), 1e-9);
    }

    @Test
    void farmingOneSpotStopsPaying() {
        Fatigue f = new Fatigue();
        UUID p = UUID.randomUUID();
        double last = 1;
        for (int i = 0; i < 30; i++) {
            assertEquals(1, f.record(p, 0, 0, i * 1000L));
        }
        for (int i = 30; i < 59; i++) {
            last = f.record(p, 1, 1, i * 1000L);
        }
        assertEquals(0.1, last, 1e-9);
        assertEquals(1, f.record(p, 50, 0, 60_000), "somewhere else");
        assertEquals(1, f.record(p, 0, 0, 60 * 60_000L), "an hour later");
        assertEquals(1, f.record(UUID.randomUUID(), 0, 0, 60_000), "someone else");
    }
}
