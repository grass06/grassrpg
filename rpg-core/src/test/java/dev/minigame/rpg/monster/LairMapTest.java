package dev.minigame.rpg.monster;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.LairMap.Spot;
import dev.minigame.rpg.monster.LairMap.Square;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LairMapTest {

    @Test
    void placesLieInsideTheirSquareAndDiffer() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                Square s = new Square(x, z);
                Set<Spot> spots = new HashSet<>();
                for (int i = 0; i < LairMap.TRIES; i++) {
                    Spot p = LairMap.spot(-77123L, s, i);
                    assertEquals(s, Square.at(p.x(), p.z()));
                    assertEquals(p, LairMap.spot(-77123L, s, i));
                    spots.add(p);
                }
                assertTrue(spots.size() >= LairMap.TRIES - 1, "places should be spread out"); // two may meet by chance
            }
        }
    }

    @Test
    void everyKindTurnsUpAndOrdinaryOnesMost() {
        Map<LairKind, Integer> seen = new EnumMap<>(LairKind.class);
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                seen.merge(LairMap.kind(4711L, new Square(x, z)), 1, Integer::sum);
            }
        }
        assertEquals(Arrays.stream(LairKind.values()).filter(k -> !k.building()).count(), seen.size());
        assertTrue(seen.keySet().stream().noneMatch(LairKind::building), "buildings are where the land has them");
        assertTrue(seen.get(LairKind.BANDIT_CAMP) > 600 && seen.get(LairKind.BANDIT_CAMP) < 840, seen.toString());
        assertTrue(seen.get(LairKind.STONE_CIRCLE) > 100, seen.toString());
    }
}
