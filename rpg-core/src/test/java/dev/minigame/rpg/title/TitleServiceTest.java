package dev.minigame.rpg.title;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TitleServiceTest {

    private static final Title BAKER = new Title("baker", "Baker", false);

    @Test
    void awardingANonUniqueTitleAlwaysSucceedsAndIsRecorded() {
        TitleService svc = new TitleService();
        UUID a = UUID.randomUUID();
        assertTrue(svc.award(a, BAKER));
        assertTrue(svc.has(a, "baker"));
        assertTrue(svc.titlesOf(a).contains("baker"));
    }

    @Test
    void aNonUniqueTitleCanBeHeldByManyPlayers() {
        TitleService svc = new TitleService();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertTrue(svc.award(a, BAKER));
        assertTrue(svc.award(b, BAKER));
        assertTrue(svc.has(a, "baker"));
        assertTrue(svc.has(b, "baker"));
    }

    @Test
    void aUniqueTitleGoesToTheFirstRecipientAndNoOneElse() {
        TitleService svc = new TitleService();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(svc.award(first, Titles.FIRST_KING), "first recipient gets it");
        assertFalse(svc.award(second, Titles.FIRST_KING), "it is already taken");

        assertTrue(svc.has(first, "first_king"));
        assertFalse(svc.has(second, "first_king"));
        assertEquals(first, svc.holderOf("first_king").orElseThrow());
    }

    @Test
    void reAwardingAUniqueTitleToItsHolderIsIdempotent() {
        TitleService svc = new TitleService();
        UUID holder = UUID.randomUUID();
        assertTrue(svc.award(holder, Titles.FIRST_KING));
        assertTrue(svc.award(holder, Titles.FIRST_KING), "already the holder");
        assertEquals(holder, svc.holderOf("first_king").orElseThrow());
    }

    @Test
    void anUnawardedUniqueTitleHasNoHolder() {
        TitleService svc = new TitleService();
        assertTrue(svc.holderOf("first_king").isEmpty());
    }
}
