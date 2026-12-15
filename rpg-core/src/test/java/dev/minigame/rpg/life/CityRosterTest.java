package dev.minigame.rpg.life;

import dev.minigame.rpg.life.CityRoster.Person;
import dev.minigame.rpg.life.CityRoster.Service;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.KingdomGenerator;
import dev.minigame.rpg.worldgen.Palettes;
import dev.minigame.rpg.worldgen.Style;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CityRosterTest {

    private static final Style STYLE = Style.of(Palettes.forSeed(1));
    private final CityLayout layout = KingdomGenerator.layout(1, true, 0, 0, 0);

    private List<Person> people(int level, int... except) {
        Map<Integer, Integer> built = new HashMap<>();
        layout.plots().stream().filter(p -> p.level() <= level).forEach(p -> built.put(p.id(), 64));
        for (int id : except) {
            built.remove(id);
        }
        return CityRoster.of("a", layout, STYLE, 64, level, built);
    }

    @Test
    void aNewCityAlreadyHasAMerchantGuardsAndFamilies() {
        List<Person> people = people(1);
        assertTrue(people.stream().anyMatch(p -> p.service() == Service.TRADE));
        assertEquals(2, people.stream().filter(p -> p.role().equals("guard")).count());
        assertTrue(people.stream().filter(p -> p.spouse() != null).count() >= 2);
    }

    @Test
    void itGrowsWithTheCity() {
        assertTrue(people(2).size() > people(1).size());
        assertTrue(people(4).size() > 30);
        assertTrue(people(2).stream().anyMatch(p -> p.service() == Service.BAKE));
    }

    @Test
    void spousesAreMarriedToEachOtherAndShareAHome() {
        Map<UUID, Person> byId = people(4).stream().collect(Collectors.toMap(Person::id, Function.identity()));
        for (Person p : byId.values()) {
            if (p.spouse() != null) {
                assertEquals(p.id(), byId.get(p.spouse()).spouse());
            }
        }
    }

    @Test
    void theSamePeopleLiveThereEveryTimeUnderTheirOwnNames() {
        assertEquals(people(4), people(4));
        assertEquals(people(4).size(), people(4).stream().map(Person::name).distinct().count());
        Map<UUID, String> all = people(4).stream().collect(Collectors.toMap(Person::id, Person::name));
        for (Person p : people(4, 3)) {
            assertEquals(all.get(p.id()), p.name(), "a gap in the street renames nobody");
        }
    }

    @Test
    void anotherCityHasOtherPeople() {
        Map<Integer, Integer> built = Map.of(0, 64, 1, 64, 2, 64);
        List<Person> a = CityRoster.of("a", layout, STYLE, 64, 1, built);
        List<Person> b = CityRoster.of("b", layout, STYLE, 64, 1, built);
        assertNotEquals(a.stream().map(Person::name).toList(), b.stream().map(Person::name).toList());
        assertTrue(a.stream().noneMatch(p -> b.stream().anyMatch(q -> q.id().equals(p.id()))));
    }
}
