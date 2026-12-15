package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CapitalTest {

    private final Capital capital = Capital.founded("world", 10, 64, -20);

    @Test
    void startsAtLevelOneAndGrowsOneLevelAtATime() {
        assertEquals(1, capital.level());
        assertEquals(new Capital("world", 10, 64, -20, 2), capital.expanded());
    }

    @Test
    void eachLevelCostsMoreThanTheLastUntilTheCap() {
        Capital c = capital;
        Money last = Money.ZERO;
        while (c.level() < Capital.MAX_LEVEL) {
            Money cost = c.nextCost().orElseThrow();
            assertTrue(cost.compareTo(last) > 0);
            last = cost;
            c = c.expanded();
        }
        assertTrue(c.nextCost().isEmpty());
        assertThrows(IllegalStateException.class, c::expanded);
    }

    @Test
    void rejectsImpossibleLevels() {
        assertThrows(IllegalArgumentException.class, () -> new Capital("world", 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Capital("world", 0, 0, 0, Capital.MAX_LEVEL + 1));
    }

    @Test
    void aKingdomHasOnlyOneCapital() {
        Kingdom k = new Kingdom(UUID.randomUUID(), "Avalon", UUID.randomUUID(), Instant.EPOCH);
        assertTrue(k.capital().isEmpty());
        assertThrows(IllegalStateException.class, k::expandCapital);
        k.foundCapital(capital);
        assertThrows(IllegalStateException.class, () -> k.foundCapital(capital));
        k.expandCapital();
        assertEquals(2, k.capital().orElseThrow().level());
    }
}
