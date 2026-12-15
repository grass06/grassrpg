package dev.minigame.rpg.combat;

import dev.minigame.rpg.job.Jobs;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatClassTest {

    @Test
    void everyCombatJobHasAClassAndNoTradeDoes() {
        Jobs.all().forEach(j -> assertEquals(!j.production(), CombatClass.of(j.id()).isPresent(), j.id()));
        assertTrue(CombatClass.of(null).isEmpty());
    }

    @Test
    void beginnersHitAsHardAsInPlainMinecraft() {
        for (CombatStyle s : CombatStyle.values()) {
            assertEquals(1, CombatClass.damageMultiplier(null, s, 1, 5, false), 1e-9);
        }
    }

    @Test
    void aJobOnlyHelpsWithItsOwnStyle() {
        assertTrue(CombatClass.damageMultiplier(CombatClass.WARRIOR, CombatStyle.MELEE, 1, 2, false) > 1);
        assertEquals(1, CombatClass.damageMultiplier(CombatClass.WARRIOR, CombatStyle.RANGED, 1, 2, false), 1e-9);
        assertEquals(1, CombatClass.damageMultiplier(CombatClass.MAGE, CombatStyle.MELEE, 1, 2, false), 1e-9);
    }

    @Test
    void archersLikeDistanceAndClericsTheUndead() {
        double near = CombatClass.damageMultiplier(CombatClass.ARCHER, CombatStyle.RANGED, 10, 3, false);
        double far = CombatClass.damageMultiplier(CombatClass.ARCHER, CombatStyle.RANGED, 10, 25, false);
        double veryFar = CombatClass.damageMultiplier(CombatClass.ARCHER, CombatStyle.RANGED, 10, 500, false);
        assertTrue(far > near);
        assertEquals(near * 1.25, veryFar, 1e-9);
        assertTrue(CombatClass.damageMultiplier(CombatClass.CLERIC, CombatStyle.MELEE, 10, 2, true)
                > CombatClass.damageMultiplier(CombatClass.CLERIC, CombatStyle.MELEE, 10, 2, false));
    }

    @Test
    void blowsTrainTheRightSkill() {
        assertEquals("melee", CombatClass.skillFor(null, CombatStyle.MELEE));
        assertEquals("melee", CombatClass.skillFor(CombatClass.WARRIOR, CombatStyle.MELEE));
        assertEquals("faith", CombatClass.skillFor(CombatClass.CLERIC, CombatStyle.MELEE));
        assertEquals("archery", CombatClass.skillFor(CombatClass.CLERIC, CombatStyle.RANGED));
    }

    @Test
    void onlyWarriorsShrugOffBlowsAndNeverMoreThanThirtyPercent() {
        assertEquals(1, CombatClass.harmTaken(null, 50));
        assertEquals(1, CombatClass.harmTaken(CombatClass.MAGE, 50));
        assertTrue(CombatClass.harmTaken(CombatClass.WARRIOR, 1) < 1);
        assertEquals(0.7, CombatClass.harmTaken(CombatClass.WARRIOR, 100), 1e-9);
    }
}
