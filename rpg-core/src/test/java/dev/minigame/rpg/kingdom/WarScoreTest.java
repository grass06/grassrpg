package dev.minigame.rpg.kingdom;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WarScoreTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    void killsOnlyCountOnceTheWarIsActive() {
        WarService wars = new WarService();
        War w = wars.declare(a, b);
        assertTrue(wars.recordKill(a, b, false).isEmpty(), "declared, not yet fighting");
        wars.activate(w.id());
        WarService.KillResult r = wars.recordKill(a, b, false).orElseThrow();
        assertEquals(1, r.points());
        assertEquals(1, w.attackerScore());
        assertEquals(0, w.defenderScore());
    }

    @Test
    void slayingTheEnemyFounderIsWorthMore() {
        WarService wars = new WarService();
        War w = wars.declare(a, b);
        wars.activate(w.id());
        assertEquals(WarService.FOUNDER_KILL_POINTS, wars.recordKill(b, a, true).orElseThrow().points());
        assertEquals(WarService.FOUNDER_KILL_POINTS, w.defenderScore());
    }

    @Test
    void reachingTheTargetWinsTheWar() {
        WarService wars = new WarService();
        War w = wars.declare(a, b);
        wars.activate(w.id());
        Optional<WarService.KillResult> last = Optional.empty();
        for (int i = 0; i < WarService.SCORE_TO_WIN; i++) {
            last = wars.recordKill(b, a, false);
        }
        assertTrue(last.orElseThrow().decided());
        assertEquals(WarState.ENDED, w.state());
        assertEquals(Optional.of(WarOutcome.DEFENDER_VICTORY), w.outcome());
        assertTrue(wars.recordKill(b, a, false).isEmpty(), "no scoring after the war ends");
    }

    @Test
    void killsBetweenKingdomsAtPeaceDoNotScore() {
        assertTrue(new WarService().recordKill(a, b, false).isEmpty());
    }

    @Test
    void surrenderHandsVictoryToTheOtherSide() {
        WarService wars = new WarService();
        War w = wars.declare(a, b);
        wars.activate(w.id());
        wars.surrender(w.id(), a);
        assertEquals(Optional.of(WarOutcome.DEFENDER_VICTORY), w.outcome());
    }

    @Test
    void scoresSurviveRestore() {
        WarService wars = new WarService();
        UUID id = UUID.randomUUID();
        War w = wars.restore(id, a, b, WarState.ACTIVE, null, 4, 7);
        assertEquals(4, w.attackerScore());
        assertEquals(7, w.defenderScore());
    }
}
