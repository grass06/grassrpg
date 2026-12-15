package dev.minigame.rpg.kingdom;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WarServiceTest {

    @Test
    void declaringCreatesADeclaredWarBetweenTheTwoKingdoms() {
        WarService svc = new WarService();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        War war = svc.declare(a, b);

        assertEquals(WarState.DECLARED, war.state());
        assertEquals(a, war.attacker());
        assertEquals(b, war.defender());
        assertTrue(war.outcome().isEmpty());
        assertTrue(war.isOngoing());
    }

    @Test
    void aKingdomCannotDeclareWarOnItself() {
        WarService svc = new WarService();
        UUID a = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> svc.declare(a, a));
    }

    @Test
    void twoKingdomsCannotHaveTwoOngoingWars() {
        WarService svc = new WarService();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        svc.declare(a, b);
        assertThrows(IllegalStateException.class, () -> svc.declare(a, b), "same direction");
        assertThrows(IllegalStateException.class, () -> svc.declare(b, a), "reverse direction");
    }

    @Test
    void theStateMachineRunsDeclaredToActiveToEnded() {
        WarService svc = new WarService();
        War war = svc.declare(UUID.randomUUID(), UUID.randomUUID());

        svc.activate(war.id());
        assertEquals(WarState.ACTIVE, war.state());

        svc.end(war.id(), WarOutcome.ATTACKER_VICTORY);
        assertEquals(WarState.ENDED, war.state());
        assertEquals(WarOutcome.ATTACKER_VICTORY, war.outcome().orElseThrow());
        assertFalse(war.isOngoing());
    }

    @Test
    void aWarCannotBeActivatedTwiceOrAfterEnding() {
        WarService svc = new WarService();
        War war = svc.declare(UUID.randomUUID(), UUID.randomUUID());
        svc.activate(war.id());
        assertThrows(IllegalStateException.class, () -> svc.activate(war.id()));
        svc.end(war.id(), WarOutcome.TRUCE);
        assertThrows(IllegalStateException.class, () -> svc.end(war.id(), WarOutcome.TRUCE));
    }

    @Test
    void onceAWarEndsTheKingdomsCanDeclareAgain() {
        WarService svc = new WarService();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        War first = svc.declare(a, b);
        svc.end(first.id(), WarOutcome.TRUCE);
        assertDoesNotThrow(() -> svc.declare(a, b), "prior war is over");
    }

    @Test
    void ongoingWarsOfListsEveryUnfinishedWarAKingdomFights() {
        WarService svc = new WarService();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        War ab = svc.declare(a, b);
        svc.declare(a, c);
        assertEquals(2, svc.ongoingWarsOf(a).size());

        svc.end(ab.id(), WarOutcome.DEFENDER_VICTORY);
        assertEquals(1, svc.ongoingWarsOf(a).size(), "ended war drops off");
    }

    @Test
    void onlyTheDefenderAcceptsAndPeaceTakesBoth() {
        WarService wars = new WarService();
        java.util.UUID a = java.util.UUID.randomUUID();
        java.util.UUID b = java.util.UUID.randomUUID();
        War war = wars.declare(a, b);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> wars.accept(war.id(), a));
        wars.accept(war.id(), b);
        org.junit.jupiter.api.Assertions.assertFalse(wars.offerTruce(war.id(), a));
        org.junit.jupiter.api.Assertions.assertFalse(wars.offerTruce(war.id(), a), "asking twice isn't agreement");
        org.junit.jupiter.api.Assertions.assertTrue(war.isOngoing());
        org.junit.jupiter.api.Assertions.assertTrue(wars.offerTruce(war.id(), b));
        org.junit.jupiter.api.Assertions.assertFalse(war.isOngoing());

        War declined = wars.declare(a, b);
        org.junit.jupiter.api.Assertions.assertTrue(wars.offerTruce(declined.id(), b));
    }

    @Test
    void warsEndWithTheirKingdoms() {
        WarService wars = new WarService();
        java.util.UUID a = java.util.UUID.randomUUID();
        java.util.UUID b = java.util.UUID.randomUUID();
        java.util.UUID c = java.util.UUID.randomUUID();
        War gone = wars.declare(a, b);
        War kept = wars.declare(a, c);
        org.junit.jupiter.api.Assertions.assertEquals(1, wars.endAllExcept(java.util.List.of(a, c)));
        org.junit.jupiter.api.Assertions.assertFalse(gone.isOngoing());
        org.junit.jupiter.api.Assertions.assertTrue(kept.isOngoing());
    }
}
