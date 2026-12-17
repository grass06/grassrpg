package dev.minigame.rpg.economy;

import dev.minigame.rpg.economy.Appraiser.CraftRule;
import dev.minigame.rpg.economy.Appraiser.Option;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AppraiserTest {

    private static CraftRule rule(String out, int amount, String... inputs) {
        return new CraftRule("minecraft:" + out, amount,
                java.util.Arrays.stream(inputs).map(i -> List.of(new Option("minecraft:" + i, null))).toList());
    }

    private static Map<String, Long> appraise(List<CraftRule> rules, String... items) {
        return Appraiser.appraise(java.util.Arrays.stream(items).map(i -> "minecraft:" + i).toList(), rules, id -> 2L);
    }

    @Test
    void everyItemGetsAPriceOfAtLeastOneCopper() {
        Map<String, Long> v = appraise(List.of(rule("stick_bit", 64, "stick")), "stick_bit", "mystery", "diamond");
        assertEquals(3, v.size());
        assertTrue(v.values().stream().allMatch(p -> p >= 1), v.toString());
        assertEquals(2, v.get("minecraft:mystery"), "unknown items use the fallback");
    }

    @Test
    void craftedItemsAreWorthTheirIngredients() {
        String[] nine = Collections.nCopies(9, "iron_ingot").toArray(String[]::new);
        assertEquals(360, appraise(List.of(rule("iron_block", 1, nine)), "iron_block").get("minecraft:iron_block"));
    }

    @Test
    void valuePassesThroughChainsInAnyOrderAndTheCheapestRecipeWins() {
        List<CraftRule> rules = List.of(
                rule("c", 1, "b", "b"), rule("b", 1, "iron_ingot"), rule("b", 1, "oak_log"));
        assertEquals(8, appraise(rules, "b", "c").get("minecraft:c"));
    }

    @Test
    void catalogueGoodsKeepTheirOwnPriceButCraftOnwardAtTheirCheapestCost() {
        // A bucket sells for 165 but costs three ingots (120) to make.
        List<CraftRule> rules = List.of(rule("bucket", 1, "iron_ingot", "iron_ingot", "iron_ingot"),
                rule("thing", 1, "bucket"));
        Map<String, Long> v = appraise(rules, "bucket", "thing");
        assertFalse(v.containsKey("minecraft:bucket"), "the catalogue prices it");
        assertEquals(120, v.get("minecraft:thing"));
    }

    @Test
    void containersHandedBackByARecipeAreNotCounted() {
        CraftRule r = new CraftRule("minecraft:thing", 1,
                List.of(List.of(new Option("minecraft:milk_bucket", "minecraft:bucket")),
                        List.of(new Option("minecraft:sugar", null))));
        long v = appraise(List.of(r), "thing").get("minecraft:thing");
        assertTrue(v < 60, "only the milk and sugar are used up, got " + v);
    }

    @Test
    void itemsMadeFromUnknownsDoNotDragValuablesDown() {
        assertEquals(400, appraise(List.of(rule("diamond", 1, "mystery")), "diamond", "mystery").get("minecraft:diamond"));
    }

    @Test
    void craftingBoughtGoodsIntoUncataloguedItemsNeverProfits() {
        List<CraftRule> rules = List.of(rule("anvilish", 1, "iron_ingot", "iron_ingot", "stick"),
                rule("hay_block", 1, Collections.nCopies(9, "wheat").toArray(String[]::new)));
        Map<String, Long> v = appraise(rules, "anvilish", "hay_block");
        assertTrue(v.get("minecraft:anvilish") <= 81);
        assertTrue(v.get("minecraft:hay_block") <= 18);
    }

    @Test
    void anElytraPaysLikeTheRareFindItIs() {
        assertEquals(50_000, appraise(List.of(), "elytra").get("minecraft:elytra"));
    }

    @Test
    void familiesOfItemsShareAPrice() {
        Map<String, Long> v = appraise(List.of(), "birch_log", "stripped_birch_log", "deepslate_diamond_ore", "diamond_ore",
                "music_disc_cat", "lava_bucket");
        assertEquals(4, v.get("minecraft:birch_log"));
        assertEquals(4, v.get("minecraft:stripped_birch_log"));
        assertEquals(v.get("minecraft:diamond_ore"), v.get("minecraft:deepslate_diamond_ore"));
        assertTrue(v.get("minecraft:music_disc_cat") > 50);
        assertTrue(v.get("minecraft:lava_bucket") >= 120);
    }
}
