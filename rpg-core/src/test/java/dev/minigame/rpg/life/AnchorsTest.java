package dev.minigame.rpg.life;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AnchorsTest {

    private final Point work = new Point(0, 64, 0);
    private final Point home = new Point(20, 64, 5);
    private final Point tavern = new Point(-15, 65, 30);

    @Test
    void routinePlacesResolveToTheirAnchors() {
        Anchors a = new Anchors("home", "the baker's workplace", work);
        a.setHome(home);
        assertEquals(home, a.resolve("home", Optional.of(tavern)));
        assertEquals(work, a.resolve("the baker's workplace", Optional.of(tavern)));
        assertEquals(tavern, a.resolve("the tavern", Optional.of(tavern)));
    }

    @Test
    void unsetPlacesFallBackToTheWorkplace() {
        Anchors a = new Anchors("home", "the baker's workplace", work);
        assertEquals(work, a.resolve("home", Optional.empty()), "no home set yet");
        assertEquals(work, a.resolve("the tavern", Optional.empty()), "village has no tavern");
        assertEquals(work, a.resolve("somewhere unknown", Optional.of(tavern)));
    }
}
