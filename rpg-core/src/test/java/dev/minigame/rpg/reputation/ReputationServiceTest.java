package dev.minigame.rpg.reputation;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReputationServiceTest {

    @Test
    void newPlayersAreNeutral() {
        ReputationService svc = new ReputationService();
        assertEquals(0, svc.score(UUID.randomUUID(), "avalon"));
        assertEquals(ReputationTier.NEUTRAL, svc.tier(UUID.randomUUID(), "avalon"));
    }

    @Test
    void adjustMovesScoreAndTier() {
        ReputationService svc = new ReputationService();
        UUID p = UUID.randomUUID();
        assertEquals(300, svc.adjust(p, "avalon", 300));
        assertEquals(ReputationTier.LIKED, svc.tier(p, "avalon"));
        svc.adjust(p, "avalon", 400);
        assertEquals(ReputationTier.TRUSTED, svc.tier(p, "avalon"));
    }

    @Test
    void scoresAreClampedToTheTierRange() {
        ReputationService svc = new ReputationService();
        UUID p = UUID.randomUUID();
        svc.adjust(p, "avalon", 99999);
        assertEquals(ReputationTier.MAX_SCORE, svc.score(p, "avalon"));
        assertEquals(ReputationTier.REVERED, svc.tier(p, "avalon"));
        svc.adjust(p, "avalon", -99999);
        assertEquals(ReputationTier.MIN_SCORE, svc.score(p, "avalon"));
        assertEquals(ReputationTier.HATED, svc.tier(p, "avalon"));
    }

    @Test
    void standingsAreTrackedPerFaction() {
        ReputationService svc = new ReputationService();
        UUID p = UUID.randomUUID();
        svc.adjust(p, "avalon", 300);
        svc.adjust(p, "camelot", -300);
        assertEquals(ReputationTier.LIKED, svc.tier(p, "avalon"));
        assertEquals(ReputationTier.HOSTILE, svc.tier(p, "camelot"));
        assertEquals(2, svc.standings(p).size());
    }
}
