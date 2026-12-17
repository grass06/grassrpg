package dev.minigame.rpg.crown;

import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CrownPlanTest {

    /** Gentle hills, with a wide lake in the north-west. */
    private static final Lay HILLS = new Lay() {
        @Override
        public int height(int x, int z) {
            return x < -200 && z < -200 ? 40 : (int) (75 + 6 * Math.sin(x / 90.0) + 5 * Math.cos(z / 110.0));
        }

        @Override
        public boolean built(int x, int z, int range) {
            return Math.max(Math.abs(x - 400), Math.abs(z - 400)) < range;
        }
    };

    @Test
    void aKingdomHasACapitalAndCitiesOfEverySize() {
        CrownPlan plan = CrownPlan.of(5, 1, 0, HILLS);
        assertEquals(CrownPlan.Size.CAPITAL, plan.cities().get(0).size());
        assertEquals(plan.name(), plan.cities().get(0).name());
        Set<CrownPlan.Size> sizes = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (CrownPlan.Settlement s : plan.cities()) {
            sizes.add(s.size());
            assertTrue(names.add(s.name()));
            assertTrue(KingdomService.isValidName(s.name()), s.name());
            assertFalse(s.spots().isEmpty());
        }
        assertEquals(4, sizes.size());
        assertTrue(plan.cities().size() >= 8, "" + plan.cities().size());
        assertEquals(plan, CrownPlan.of(5, 1, 0, HILLS));
        assertNotEquals(plan.name(), CrownPlan.of(5, 2, 0, HILLS).name());
    }

    @Test
    void citiesKeepApartAndOffWaterBuildingsAndSpawn() {
        for (int seed = 0; seed < 6; seed++) {
            CrownPlan plan = CrownPlan.of(seed, 0, 0, HILLS);
            List<CrownPlan.Spot> firsts = plan.cities().stream().map(c -> c.spots().get(0)).toList();
            for (CrownPlan.Spot a : firsts) {
                int reach = CrownPlan.reach(a.districts());
                assertTrue(Math.max(Math.abs(a.x()), Math.abs(a.z())) - reach >= CrownPlan.CLEAR);
                assertFalse(HILLS.built(a.x(), a.z(), reach));
                assertTrue(HILLS.height(a.x() - reach, a.z() - reach) > Lay.WATER);
                assertEquals(0, CrownPlan.square(a.x()));
                for (CrownPlan.Spot b : firsts) {
                    assertTrue(a == b || Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z())) > reach + CrownPlan.reach(b.districts()));
                }
            }
        }
    }

    @Test
    void thereIsNoKingdomAtSea() {
        Lay sea = new Lay() {
            @Override
            public int height(int x, int z) {
                return 40;
            }

            @Override
            public boolean built(int x, int z, int range) {
                return false;
            }
        };
        assertTrue(CrownPlan.of(1, 3, 3, sea).cities().isEmpty());
    }

    @Test
    void theirIdsTellThemFromPlayersKingdoms() {
        assertTrue(Kingdom.isNatural(CrownPlan.id("world", 1, 2, 3)));
        assertNotEquals(CrownPlan.id("world", 1, 2, 3), CrownPlan.id("world", 1, 3, 2));
        assertFalse(Kingdom.isNatural(UUID.randomUUID()));
    }

    @Test
    void everyNameCanBeAKingdoms() {
        Random r = new Random(1);
        for (int i = 0; i < 2000; i++) {
            assertTrue(KingdomService.isValidName(CrownNames.realm(r)));
        }
    }
}
