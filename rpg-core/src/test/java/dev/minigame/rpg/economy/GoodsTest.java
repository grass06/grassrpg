package dev.minigame.rpg.economy;

import dev.minigame.rpg.craft.Ingredient;
import dev.minigame.rpg.craft.Recipe;
import dev.minigame.rpg.craft.Recipes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GoodsTest {

    @Test
    void everyRecipeInputAndOutputIsTradeable() {
        for (Recipe r : Recipes.all()) {
            assertTrue(Goods.byItemId(r.outputItemId()).isPresent(), "output " + r.outputItemId());
            for (Ingredient i : r.inputs()) {
                assertTrue(Goods.byItemId(i.itemId()).isPresent(), "input " + i.itemId());
            }
        }
    }

    @Test
    void craftingIsWorthItAtBasePrices() {
        for (Recipe r : Recipes.all()) {
            long inputCost = 0;
            for (Ingredient i : r.inputs()) {
                inputCost += Goods.byItemId(i.itemId()).orElseThrow().basePrice().copper() * i.amount();
            }
            long outputSell = Goods.byItemId(r.outputItemId()).orElseThrow().basePrice().copper()
                    * r.baseOutput() * 8 / 10;
            assertTrue(outputSell > inputCost, r.id() + " should pay more than its inputs cost");
        }
    }

    @Test
    void newMarketHasEveryGoodAtBasePrice() {
        Market m = Goods.newMarket();
        for (Goods.Good g : Goods.all()) {
            assertEquals(g.basePrice(), m.price(g.itemId()));
        }
    }
}
