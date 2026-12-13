package dev.minigame.rpg.craft;

import dev.minigame.rpg.job.Jobs;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RecipesTest {

    @Test
    void recipesAreLookedUpByIdCaseInsensitively() {
        assertSame(Recipes.BREAD, Recipes.byId("bread").orElseThrow());
        assertSame(Recipes.BREAD, Recipes.byId("BREAD").orElseThrow());
        assertTrue(Recipes.byId("nonsense").isEmpty());
    }

    @Test
    void recipesGroupBySkill() {
        List<Recipe> cooking = Recipes.forSkill(Jobs.COOK.skillId());
        assertTrue(cooking.contains(Recipes.COOKED_BEEF));
        assertTrue(cooking.contains(Recipes.GOLDEN_CARROT));
        assertFalse(cooking.contains(Recipes.BREAD));
    }

    @Test
    void everyRecipeTrainsARegisteredJobSkill() {
        for (Recipe r : Recipes.all()) {
            boolean known = Jobs.all().stream().anyMatch(j -> j.skillId().equals(r.skillId()));
            assertTrue(known, "recipe " + r.id() + " trains unknown skill " + r.skillId());
        }
    }
}
