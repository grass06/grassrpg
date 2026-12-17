package dev.minigame.rpg.economy;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * Puts a price on every item the {@link Goods} catalog doesn't list, so merchants can buy anything.
 *
 * <p>Raw materials have hand-set values. Anything craftable is worth what its cheapest recipe uses
 * up, never more. With the merchant's spread on top, buying goods and crafting them into something
 * uncatalogued can't turn a profit at base prices. Whatever is left (no value, no usable recipe)
 * gets the caller's fallback, usually by rarity.
 */
public final class Appraiser {

    /** An item that can fill a recipe slot, and what the slot hands back afterwards (or null). */
    public record Option(String itemId, String remainder) {
    }

    /** A way to make {@code amount} of {@code output}; each slot takes any one of its options. */
    public record CraftRule(String output, int amount, List<List<Option>> slots) {
        public CraftRule {
            if (amount <= 0) {
                throw new IllegalArgumentException("amount must be positive");
            }
        }
    }

    private static final int MAX_PASSES = 100;
    private static final double EPSILON = 1e-9;

    private static final Map<String, Integer> RAW = new HashMap<>();

    private static void raw(int copper, String... names) {
        for (String name : names) {
            RAW.put(name, copper);
        }
    }

    static {
        // Ground, plants and other things you pick up by the stack
        raw(1, "dirt", "grass_block", "coarse_dirt", "cobblestone", "stone", "cobbled_deepslate", "deepslate",
                "granite", "diorite", "andesite", "tuff", "calcite", "dripstone_block", "netherrack", "basalt",
                "blackstone", "end_stone", "sand", "red_sand", "gravel", "clay_ball", "flint", "snowball", "mud",
                "bamboo", "cactus", "kelp", "wheat_seeds", "beetroot_seeds", "melon_seeds", "pumpkin_seeds",
                "melon_slice", "rotten_flesh", "soul_sand", "soul_soil", "vine", "poisonous_potato");
        raw(2, "terracotta", "ice", "sugar_cane", "sweet_berries", "glow_berries", "beetroot", "feather", "ink_sac",
                "rabbit_hide", "moss_block", "sea_pickle", "lily_pad");
        raw(3, "bone", "apple", "spider_eye", "nether_wart", "cod", "rabbit", "resin_clump", "potion",
                "tipped_arrow", "blue_egg", "brown_egg");
        raw(4, "porkchop", "mutton", "salmon", "chorus_fruit", "glowstone_dust", "prismarine_shard", "redstone");
        raw(5, "tropical_fish", "pufferfish", "honeycomb", "glow_ink_sac", "cobweb", "prismarine_crystals",
                "splash_potion");
        // Mob drops and mining
        raw(6, "gunpowder", "lapis_lazuli", "quartz");
        raw(8, "coal", "slime_ball", "amethyst_shard", "honey_bottle", "coal_ore", "nether_quartz_ore");
        raw(10, "raw_copper", "copper_ingot", "obsidian", "rabbit_foot", "lingering_potion");
        raw(15, "crying_obsidian");
        raw(20, "ender_pearl", "blaze_rod", "phantom_membrane", "armadillo_scute", "dragon_breath",
                "experience_bottle", "ominous_bottle", "redstone_ore");
        raw(30, "emerald", "emerald_ore", "copper_ore", "breeze_rod", "creaking_heart"); // villagers hand emeralds out
        raw(40, "raw_iron", "iron_ore", "lapis_ore", "turtle_scute", "sponge", "wet_sponge", "trial_key");
        raw(50, "ghast_tear");
        raw(60, "saddle", "name_tag", "nautilus_shell");
        raw(100, "enchanted_book", "chainmail_helmet", "chainmail_boots", "iron_horse_armor", "copper_horse_armor");
        raw(120, "ominous_trial_key");
        raw(135, "raw_gold", "gold_ingot", "gold_ore", "nether_gold_ore");
        raw(150, "chainmail_chestplate", "chainmail_leggings");
        raw(200, "bell", "golden_horse_armor");
        // Treasure
        raw(300, "shulker_shell", "echo_shard");
        raw(400, "diamond", "diamond_ore", "diamond_horse_armor");
        raw(500, "totem_of_undying");
        raw(600, "heart_of_the_sea", "wither_skeleton_skull", "netherite_upgrade_smithing_template");
        raw(1500, "ancient_debris", "netherite_scrap", "trident");
        raw(3000, "heavy_core");
        raw(5000, "nether_star", "enchanted_golden_apple");
        raw(50_000, "elytra"); // only one void ship in fifty has one
        raw(20000, "dragon_egg");
    }

    private Appraiser() {
    }

    /**
     * Prices every one of {@code items} that the catalog doesn't already price, in copper (at least 1).
     *
     * @param fallback the value of an item with neither a set value nor a recipe that leads to one
     */
    public static Map<String, Long> appraise(Collection<String> items, Collection<CraftRule> rules,
                                             ToLongFunction<String> fallback) {
        // What each item costs to obtain. Catalog goods start at the shop price; crafting may undercut it.
        Map<String, Double> cost = new HashMap<>();
        for (Goods.Good g : Goods.all()) {
            cost.put(g.itemId(), (double) g.basePrice().copper());
        }
        items.forEach(id -> seed(cost, id));
        rules.forEach(r -> r.slots().forEach(slot -> slot.forEach(o -> seed(cost, o.itemId()))));

        boolean changed = true;
        for (int pass = 0; changed && pass < MAX_PASSES; pass++) {
            changed = false;
            for (CraftRule rule : rules) {
                double each = costOf(rule, cost) / rule.amount();
                if (each < cost.getOrDefault(rule.output(), Double.POSITIVE_INFINITY) - EPSILON) {
                    cost.put(rule.output(), each);
                    changed = true;
                }
            }
        }

        Map<String, Long> values = new LinkedHashMap<>();
        for (String id : items) {
            if (Goods.byItemId(id).isPresent()) {
                continue;
            }
            Double c = cost.get(id);
            long copper = c == null ? fallback.applyAsLong(id) : (long) Math.floor(c + EPSILON);
            values.put(id, Math.max(1, copper));
        }
        return values;
    }

    private static double costOf(CraftRule rule, Map<String, Double> cost) {
        if (rule.slots().isEmpty()) {
            return Double.POSITIVE_INFINITY;
        }
        double total = 0;
        for (List<Option> slot : rule.slots()) {
            double cheapest = Double.POSITIVE_INFINITY; // stays so if nothing here has a known value
            for (Option o : slot) {
                Double c = cost.get(o.itemId());
                if (c != null) {
                    double back = o.remainder() == null ? 0 : cost.getOrDefault(o.remainder(), 0.0);
                    cheapest = Math.min(cheapest, Math.max(0, c - back));
                }
            }
            total += cheapest;
        }
        return total;
    }

    private static void seed(Map<String, Double> cost, String id) {
        if (cost.containsKey(id)) {
            return;
        }
        Integer v = rawValue(id.substring(id.indexOf(':') + 1));
        if (v != null) {
            cost.put(id, (double) v);
        }
    }

    /** The hand-set value of a raw item, by name or by family; null if it has none. */
    private static Integer rawValue(String name) {
        Integer exact = RAW.get(name.startsWith("deepslate_") && name.endsWith("_ore")
                ? name.substring("deepslate_".length()) : name);
        if (exact != null) {
            return exact;
        }
        if (name.endsWith("_log") || name.endsWith("_wood") || name.endsWith("_stem") || name.endsWith("_hyphae")) {
            return 4;
        }
        if (name.endsWith("_leaves")) {
            return 1;
        }
        if (name.endsWith("_bucket")) {
            return 170; // just above the shop's empty bucket
        }
        if (name.startsWith("music_disc_")) {
            return 150;
        }
        if (name.endsWith("_pottery_sherd")) {
            return 60;
        }
        if (name.endsWith("_smithing_template")) {
            return 400;
        }
        if (name.endsWith("_skull") || name.endsWith("_head")) {
            return 100;
        }
        return null;
    }
}
