package dev.minigame.rpg.job;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BakerTest {

    @Test
    void beginnerBakesOneLoaf() {
        Baker.BakeResult r = Baker.bake(1);
        assertEquals(1, r.loaves());
        assertEquals(15L, r.xp());
    }

    @Test
    void outputGrowsEveryTenLevels() {
        assertEquals(1, Baker.bake(10).loaves());
        assertEquals(2, Baker.bake(11).loaves());
        assertEquals(2, Baker.bake(20).loaves());
        assertEquals(3, Baker.bake(21).loaves());
        assertEquals(10, Baker.bake(91).loaves());
        assertEquals(10, Baker.bake(100).loaves());
    }

    @Test
    void levelMustBeAtLeastOne() {
        assertThrows(IllegalArgumentException.class, () -> Baker.bake(0));
    }

    @Test
    void bakerJobIsRegisteredAndIsProduction() {
        assertSame(Jobs.BAKER, Jobs.byId("baker").orElseThrow());
        assertSame(Jobs.BAKER, Jobs.byId("BAKER").orElseThrow());
        assertTrue(Jobs.BAKER.production());
        assertEquals("baking", Jobs.BAKER.skillId());
        assertTrue(Jobs.byId("wizard").isEmpty());
    }
}
