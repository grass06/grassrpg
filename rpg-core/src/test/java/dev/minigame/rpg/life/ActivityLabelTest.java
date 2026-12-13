package dev.minigame.rpg.life;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ActivityLabelTest {

    @Test
    void everyActivityHasAShortLabel() {
        for (Activity a : Activity.values()) {
            String label = a.label();
            assertNotNull(label);
            assertFalse(label.isBlank());
            assertTrue(label.length() <= 12, a + " label fits under a nameplate");
        }
        assertEquals("asleep", Activity.SLEEP.label());
    }
}
