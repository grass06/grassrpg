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
    public static final Good BEEF = add("minecraft:beef", "Raw Beef", 4);
    public static final Good CARROT = add("minecraft:carrot", "Carrot", 3);
    public static final Good GOLD_NUGGET = add("minecraft:gold_nugget", "Gold Nugget", 15);
    public static final Good IRON_INGOT = add("minecraft:iron_ingot", "Iron Ingot", 40);
    public static final Good STICK = add("minecraft:stick", "Stick", 1);

    // Finished goods (what producers sell)
    public static final Good BREAD = add("minecraft:bread", "Bread", 10);
    public static final Good COOKED_BEEF = add("minecraft:cooked_beef", "Steak", 9);
    public static final Good GOLDEN_CARROT = add("minecraft:golden_carrot", "Golden Carrot", 170);
    public static final Good IRON_SWORD = add("minecraft:iron_sword", "Iron Sword", 120);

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
