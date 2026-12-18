package dev.minigame.rpg.season;

import dev.minigame.rpg.monster.BossStages;
import dev.minigame.rpg.monster.MonsterKind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonTest {

    @Test
    void winterRunsAcrossTheNewYearAsOneSeason() {
        Season.Time dec = Season.at(LocalDate.of(2026, 12, 18));
        Season.Time feb = Season.at(LocalDate.of(2027, 2, 28));
        assertEquals(Season.WINTER, dec.season());
        assertEquals(dec, feb, "December and February are the same winter, so its tokens stay good");
        assertEquals(LocalDate.of(2027, 3, 1), dec.end());
        assertEquals(Season.SPRING, Season.at(LocalDate.of(2027, 3, 1)).season());
        assertEquals(Season.AUTUMN, Season.at(LocalDate.of(2026, 11, 30)).season());
        assertNotEquals(dec.id(), Season.at(LocalDate.of(2027, 12, 1)).id(), "next winter's tokens are new ones");
        assertEquals(14, dec.daysLeft(LocalDate.of(2027, 2, 15)));
    }

    @Test
    void aHordeGrowsWithItsDefendersAndEndsWithItsBoss() {
        for (Season s : Season.values()) {
            assertTrue(s.boss().isBoss(), s + " is led by a boss");
            assertTrue(s.horde().stream().noneMatch(MonsterKind::isBoss));
            List<MonsterKind> last = Horde.wave(s, Horde.WAVES, 1);
            assertEquals(s.boss(), last.get(last.size() - 1));
            assertEquals(1, last.stream().filter(MonsterKind::isBoss).count(), "one boss, however many defend");
            assertTrue(Horde.wave(s, 1, 4).size() > Horde.wave(s, 1, 1).size());
        }
        assertEquals(Horde.wave(Season.WINTER, 1, 6), Horde.wave(Season.WINTER, 1, 60), "it stops growing");
    }

    @Test
    void everyBossHasThreeStagesWithTwoDifferentTrials() {
        assertEquals(1, BossStages.stage(1.0));
        assertEquals(2, BossStages.stage(0.5));
        assertEquals(3, BossStages.stage(0.2));
        for (MonsterKind.Boss b : MonsterKind.Boss.values()) {
            var two = BossStages.opening(b, 2);
            var three = BossStages.opening(b, 3);
            assertNotEquals(two.trial(), three.trial(), b + " should change things up");
            for (var o : List.of(two, three)) {
                assertTrue(o.trial() != BossStages.Trial.WARDS || o.look() != null);
                assertTrue(o.trial() != BossStages.Trial.SPELL || o.backlash() != null);
            }
        }
        assertTrue(BossStages.spellHits(1) <= 6, "a lone fighter can stop a spell");
        assertTrue(BossStages.wards(1) <= 3);
        assertEquals(5, BossStages.wards(20));
    }
}
