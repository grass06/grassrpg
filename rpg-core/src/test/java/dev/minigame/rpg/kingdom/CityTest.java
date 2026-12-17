package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CityTest {

    private final City capital = City.founded("Avalon", "world", 10, 64, -20);
    private final Kingdom kingdom = new Kingdom(UUID.randomUUID(), "Avalon", UUID.randomUUID(), Instant.EPOCH);

    private static City town(String name, int x) {
        return City.founded(name, "world", x, 64, -20);
    }

    @Test
    void growsOneLevelAtATime() {
        assertEquals(1, capital.level());
        assertEquals(new City("Avalon", "world", 10, 64, -20, 2, 0, Map.of()), capital.expanded());
    }

    @Test
    void eachLevelCostsMoreThanTheLastUntilTheCap() {
        City c = capital;
        Money last = Money.ZERO;
        while (c.level() < City.MAX_LEVEL) {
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
        assertThrows(IllegalArgumentException.class, () -> new City("A", "world", 0, 0, 0, 0, 0, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new City("A", "world", 0, 0, 0, City.MAX_LEVEL + 1, 0, Map.of()));
    }

    @Test
    void remembersWhatStandsAcrossGrowthAndStorage() {
        City c = capital.with(3, 64).with(1004, 0).expanded();
        assertEquals(Map.of(3, 64, 1004, 0), c.built());
        assertEquals(c, City.stored("Avalon", "world", 10, 64, -20, 2, c.layoutText()));
        assertEquals(capital, City.stored("Avalon", "world", 10, 64, -20, 1, capital.layoutText()));
        City great = new City("Avalon", "world", 10, 64, -20, 5, 0, 4, Map.of());
        assertEquals(great, City.stored("Avalon", "world", 10, 64, -20, 5, great.layoutText()));
        assertEquals(great.with(3, 70), City.stored("Avalon", "world", 10, 64, -20, 5, great.with(3, 70).layoutText()));
    }

    @Test
    void citiesFromBeforeStreetsKeepTheirCastle() {
        City old = City.stored("Avalon", "world", 10, 64, -20, 3, null);
        assertEquals(3, old.oldCastle());
        assertTrue(old.built().isEmpty());
        assertEquals(3, old.expanded().oldCastle());
    }

    @Test
    void marksPartsOnTheRightCity() {
        kingdom.foundCapital(capital);
        kingdom.restoreTown(town("Beta", 500));
        kingdom.markBuilt("beta", 7, 70);
        assertTrue(kingdom.capital().orElseThrow().built().isEmpty());
        assertEquals(Map.of(7, 70), kingdom.city("Beta").orElseThrow().built());
    }

    @Test
    void citiesNeedSpaceBetweenThem() {
        assertTrue(capital.crowds("world", 10 + City.MIN_DISTANCE - 1, -20));
        assertFalse(capital.crowds("world", 10 + City.MIN_DISTANCE, -20));
        assertFalse(capital.crowds("world_nether", 10, -20));
    }

    @Test
    void aKingdomHasOnlyOneCapital() {
        assertTrue(kingdom.capital().isEmpty());
        assertThrows(IllegalStateException.class, kingdom::expandCapital);
        kingdom.foundCapital(capital);
        assertThrows(IllegalStateException.class, () -> kingdom.foundCapital(capital));
        kingdom.expandCapital();
        assertEquals(2, kingdom.capital().orElseThrow().level());
    }

    @Test
    void theCapitalsLevelSetsHowManyCitiesThereCanBe() {
        assertThrows(IllegalStateException.class, () -> kingdom.foundTown(town("Rivertown", 100)), "capital first");
        kingdom.foundCapital(capital);
        assertEquals(1, kingdom.cityLimit());
        assertThrows(IllegalStateException.class, () -> kingdom.foundTown(town("Rivertown", 100)));
        kingdom.expandCapital();
        kingdom.foundTown(town("Rivertown", 100));
        assertThrows(IllegalStateException.class, () -> kingdom.foundTown(town("Hillfort", 200)));
        kingdom.expandCapital();
        kingdom.foundTown(town("Hillfort", 200));
        assertEquals(List.of("Avalon", "Rivertown", "Hillfort"), kingdom.cities().stream().map(City::name).toList());
    }

    @Test
    void cityNamesAreUniqueWithinTheKingdomIgnoringCase() {
        kingdom.foundCapital(capital);
        kingdom.expandCapital();
        kingdom.expandCapital();
        kingdom.foundTown(town("Rivertown", 100));
        assertThrows(IllegalStateException.class, () -> kingdom.foundTown(town("rivertown", 200)));
        assertThrows(IllegalStateException.class, () -> kingdom.foundTown(town("avalon", 200)));
        assertEquals("Rivertown", kingdom.city("RIVERTOWN").orElseThrow().name());
        assertEquals(kingdom.capital(), kingdom.city("avalon"));
    }

    @Test
    void aCityNeverOutgrowsTheCapital() {
        kingdom.foundCapital(capital);
        kingdom.expandCapital();
        kingdom.foundTown(town("Rivertown", 100));
        kingdom.expandTown("rivertown");
        assertEquals(2, kingdom.city("Rivertown").orElseThrow().level());
        assertThrows(IllegalStateException.class, () -> kingdom.expandTown("Rivertown"));
        kingdom.expandCapital();
        kingdom.expandTown("Rivertown");
        assertEquals(3, kingdom.city("Rivertown").orElseThrow().level());
    }

    @Test
    void cityCostsNeverReachTheCapitalsNextLevelSoSavingsAreNotSpentFirst() {
        City c = capital.expanded(); // level 2 is when the first city unlocks
        assertTrue(City.FOUNDING_COST.compareTo(c.nextCost().orElseThrow()) < 0);
    }
}
