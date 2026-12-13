package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WarSpoilsTest {

    private final Kingdom winner = new Kingdom(UUID.randomUUID(), "Avalon", UUID.randomUUID(), Instant.EPOCH);
    private final Kingdom loser = new Kingdom(UUID.randomUUID(), "Camelot", UUID.randomUUID(), Instant.EPOCH);

    @Test
    void theLoserPaysAQuarterOfTheirTreasury() {
        loser.treasury().deposit(Money.ofCopper(1000));
        WarSpoils.Settlement s = WarSpoils.settle(winner, loser, new ClaimMap());
        assertEquals(Money.ofCopper(250), s.tribute());
        assertEquals(Money.ofCopper(750), loser.treasury().balance());
        assertEquals(Money.ofCopper(250), winner.treasury().balance());
    }

    @Test
    void theWinnerAnnexesTheNearestBorderChunks() {
        ClaimMap claims = new ClaimMap();
        claims.claim(new ChunkPos("world", 0, 0), winner.id());
        for (int x = 1; x <= 6; x++) {
            claims.claim(new ChunkPos("world", x, 0), loser.id());
        }
        claims.claim(new ChunkPos("nether", 1, 0), loser.id());

        WarSpoils.Settlement s = WarSpoils.settle(winner, loser, claims);
        assertEquals(Set.of(new ChunkPos("world", 1, 0), new ChunkPos("world", 2, 0), new ChunkPos("world", 3, 0)),
                Set.copyOf(s.annexed()));
        for (ChunkPos c : s.annexed()) {
            assertEquals(winner.id(), claims.owner(c).orElseThrow());
        }
        assertEquals(loser.id(), claims.owner(new ChunkPos("nether", 1, 0)).orElseThrow(), "other worlds untouched");
        assertEquals(WarSpoils.MAX_ANNEXED, s.annexed().size());
    }

    @Test
    void aLandlessWinnerAnnexesNothing() {
        ClaimMap claims = new ClaimMap();
        claims.claim(new ChunkPos("world", 5, 5), loser.id());
        assertTrue(WarSpoils.settle(winner, loser, claims).annexed().isEmpty());
    }
}
