package dev.minigame.rpg.craft;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CraftingResolverTest {

    private static final Recipe SWORD = new Recipe("iron_sword", "smithing", 10,
            List.of(new Ingredient("minecraft:iron_ingot", 2), new Ingredient("minecraft:stick", 1)),
            "minecraft:iron_sword", 1, 40);

    /** A Random with a fixed nextDouble(), to make the bonus roll deterministic. */
    private static Random fixedRoll(double value) {
        return new Random() {
            @Override
            public double nextDouble() {
                return value;
            }
        };
    }

    @Test
    void cannotCraftBelowRequiredLevel() {
        assertFalse(CraftingResolver.canCraft(SWORD, 9));
        assertFalse(CraftingResolver.resolve(SWORD, 9, fixedRoll(0.0)).success());
    }

    @Test
    void craftsAtExactlyTheRequiredLevel() {
        CraftResult r = CraftingResolver.resolve(SWORD, 10, fixedRoll(0.99));
        assertTrue(r.success());
        assertEquals("minecraft:iron_sword", r.outputItemId());
        assertEquals(1, r.amount(), "no bonus at the minimum level");
        assertEquals(40L, r.xp());
        assertTrue(r.quality() >= 1);
    }

    @Test
    void bonusChanceRisesWithSkillAboveRequirementAndIsCapped() {
        assertEquals(0.0, CraftingResolver.bonusChance(10, 10), 1e-9);
        assertEquals(0.10, CraftingResolver.bonusChance(20, 10), 1e-9);
        assertEquals(0.5, CraftingResolver.bonusChance(100, 10), 1e-9); // capped
    }

    @Test
    void aLuckyRollGrantsBonusOutput() {
        // level 60, required 10 -> bonusChance 0.5; a roll below it grants +1.
        CraftResult lucky = CraftingResolver.resolve(SWORD, 60, fixedRoll(0.0));
        assertEquals(2, lucky.amount());
        CraftResult unlucky = CraftingResolver.resolve(SWORD, 60, fixedRoll(0.99));
        assertEquals(1, unlucky.amount());
    }

    @Test
    void qualityRisesWithLevelAndCapsAtFive() {
        assertEquals(1, CraftingResolver.quality(1));
        assertEquals(2, CraftingResolver.quality(25));
        assertEquals(3, CraftingResolver.quality(50));
        assertEquals(5, CraftingResolver.quality(100));
        assertEquals(5, CraftingResolver.quality(999));
    }
}
