package dev.minigame.rpg.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The catalog of goods the shops trade: every crafting input and output, keyed by Minecraft item id
 * (the same ids recipes use), each with a base price in copper. Base prices are set so that crafting
 * pays: a job's product sells for more than its ingredients cost to buy, which is what makes the
 * production jobs a living. {@link #newMarket()} seeds a {@link Market} with the whole catalog.
 */
public final class Goods {

    /** One tradeable good. */
    public record Good(String itemId, String displayName, Money basePrice) {
    }

    private static final Map<String, Good> BY_ITEM = new LinkedHashMap<>();

    // Raw materials (what producers buy)
    public static final Good WHEAT = add("minecraft:wheat", "Wheat", 2);
    public static final Good COCOA_BEANS = add("minecraft:cocoa_beans", "Cocoa Beans", 4);
    public static final Good PUMPKIN = add("minecraft:pumpkin", "Pumpkin", 6);
    public static final Good SUGAR = add("minecraft:sugar", "Sugar", 3);
    public static final Good EGG = add("minecraft:egg", "Egg", 3);
    public static final Good BEEF = add("minecraft:beef", "Raw Beef", 4);
    public static final Good CHICKEN = add("minecraft:chicken", "Raw Chicken", 3);
    public static final Good POTATO = add("minecraft:potato", "Potato", 2);
    public static final Good RED_MUSHROOM = add("minecraft:red_mushroom", "Red Mushroom", 3);
    public static final Good BROWN_MUSHROOM = add("minecraft:brown_mushroom", "Brown Mushroom", 3);
    public static final Good BOWL = add("minecraft:bowl", "Bowl", 2);
    public static final Good CARROT = add("minecraft:carrot", "Carrot", 3);
    public static final Good GOLD_NUGGET = add("minecraft:gold_nugget", "Gold Nugget", 15);
    public static final Good IRON_INGOT = add("minecraft:iron_ingot", "Iron Ingot", 40);
    public static final Good STICK = add("minecraft:stick", "Stick", 1);
    public static final Good OAK_LOG = add("minecraft:oak_log", "Oak Log", 4);
    public static final Good STRING = add("minecraft:string", "String", 2);
    public static final Good LEATHER = add("minecraft:leather", "Leather", 6);

    // Finished goods (what producers sell; some, like planks and wool, feed other jobs)
    public static final Good BREAD = add("minecraft:bread", "Bread", 10);
    public static final Good COOKIE = add("minecraft:cookie", "Cookie", 2);
    public static final Good PUMPKIN_PIE = add("minecraft:pumpkin_pie", "Pumpkin Pie", 20);
    public static final Good CAKE = add("minecraft:cake", "Cake", 40);
    public static final Good COOKED_BEEF = add("minecraft:cooked_beef", "Steak", 9);
    public static final Good COOKED_CHICKEN = add("minecraft:cooked_chicken", "Cooked Chicken", 7);
    public static final Good BAKED_POTATO = add("minecraft:baked_potato", "Baked Potato", 5);
    public static final Good MUSHROOM_STEW = add("minecraft:mushroom_stew", "Mushroom Stew", 16);
    public static final Good GOLDEN_CARROT = add("minecraft:golden_carrot", "Golden Carrot", 170);
    public static final Good SHEARS = add("minecraft:shears", "Shears", 110);
    public static final Good BUCKET = add("minecraft:bucket", "Bucket", 165);
    public static final Good IRON_PICKAXE = add("minecraft:iron_pickaxe", "Iron Pickaxe", 170);
    public static final Good IRON_SWORD = add("minecraft:iron_sword", "Iron Sword", 120);
    public static final Good IRON_HELMET = add("minecraft:iron_helmet", "Iron Helmet", 280);
    public static final Good IRON_CHESTPLATE = add("minecraft:iron_chestplate", "Iron Chestplate", 460);
    public static final Good OAK_PLANKS = add("minecraft:oak_planks", "Oak Planks", 2);
    public static final Good CRAFTING_TABLE = add("minecraft:crafting_table", "Crafting Table", 14);
    public static final Good CHEST = add("minecraft:chest", "Chest", 28);
    public static final Good BARREL = add("minecraft:barrel", "Barrel", 24);
    public static final Good LADDER = add("minecraft:ladder", "Ladder", 4);
    public static final Good WHITE_WOOL = add("minecraft:white_wool", "White Wool", 14);
    public static final Good LEATHER_HELMET = add("minecraft:leather_helmet", "Leather Cap", 45);
    public static final Good LEATHER_BOOTS = add("minecraft:leather_boots", "Leather Boots", 36);
    public static final Good WHITE_BED = add("minecraft:white_bed", "Bed", 75);
    public static final Good LEATHER_CHESTPLATE = add("minecraft:leather_chestplate", "Leather Tunic", 70);

    private Goods() {
    }

    private static Good add(String itemId, String name, long copper) {
        Good g = new Good(itemId, name, Money.ofCopper(copper));
        BY_ITEM.put(itemId, g);
        return g;
    }

    public static List<Good> all() {
        return List.copyOf(BY_ITEM.values());
    }

    public static Optional<Good> byItemId(String itemId) {
        return Optional.ofNullable(BY_ITEM.get(itemId));
    }

    /** A fresh market with every catalog good registered at its base price. */
    public static Market newMarket() {
        Market m = new Market();
        for (Good g : BY_ITEM.values()) {
            m.register(g.itemId(), g.basePrice());
        }
        return m;
    }
}
