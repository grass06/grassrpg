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

    @org.junit.jupiter.api.Test
    void everyProductionJobHasALadderThatFitsTheCraftingMenu() {
        for (dev.minigame.rpg.job.Job job : dev.minigame.rpg.job.Jobs.all()) {
            if (!job.production()) {
                continue;
            }
            if (!job.production()) {
                continue;
            }
            java.util.List<Recipe> ladder = Recipes.forSkill(job.skillId());
            org.junit.jupiter.api.Assertions.assertTrue(ladder.size() >= 4, job.id() + " has a real progression");
            org.junit.jupiter.api.Assertions.assertTrue(ladder.size() <= 7, job.id() + " fits the 7 recipe slots");
            org.junit.jupiter.api.Assertions.assertEquals(1, ladder.get(0).requiredLevel(),
                    job.id() + " can craft something on day one");
            for (int i = 1; i < ladder.size(); i++) {
                org.junit.jupiter.api.Assertions.assertTrue(
                        ladder.get(i).requiredLevel() > ladder.get(i - 1).requiredLevel(),
                        job.id() + " recipes are listed in unlock order");
            }
        }
    }

    @org.junit.jupiter.api.Test
    void everyItemIdIsARealMinecraftItemName() {
        java.util.regex.Pattern id = java.util.regex.Pattern.compile("minecraft:[a-z_]+");
        for (Recipe r : Recipes.all()) {
            org.junit.jupiter.api.Assertions.assertTrue(id.matcher(r.outputItemId()).matches(), r.outputItemId());
            for (Ingredient i : r.inputs()) {
                org.junit.jupiter.api.Assertions.assertTrue(id.matcher(i.itemId()).matches(), i.itemId());
            }
        }
    }
}
