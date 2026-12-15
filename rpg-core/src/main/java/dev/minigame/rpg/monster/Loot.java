package dev.minigame.rpg.monster;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What the plugin's own monsters carry and what their lairs hold. Items are Bukkit material names. */
public final class Loot {

    public record Drop(String item, int count) {
    }

    record Chance(String item, int min, int max, double odds, int fromLevel) {
    }

    static final List<Chance> CHEST = List.of(
            new Chance("BREAD", 2, 6, 0.8, 1), new Chance("COOKED_BEEF", 1, 4, 0.5, 5), new Chance("ARROW", 6, 20, 0.6, 1),
            new Chance("IRON_INGOT", 1, 5, 0.6, 1), new Chance("GOLD_INGOT", 1, 4, 0.35, 5), new Chance("COAL", 2, 8, 0.5, 1),
            new Chance("EMERALD", 1, 3, 0.3, 1), new Chance("IRON_SWORD", 1, 1, 0.2, 1), new Chance("IRON_CHESTPLATE", 1, 1, 0.12, 5),
            new Chance("BLAZE_ROD", 1, 1, 0.15, 5), new Chance("GOLDEN_APPLE", 1, 1, 0.12, 8), new Chance("DIAMOND", 1, 2, 0.2, 12),
            new Chance("EXPERIENCE_BOTTLE", 2, 6, 0.3, 5), new Chance("DIAMOND_SWORD", 1, 1, 0.06, 20),
            new Chance("DIAMOND_CHESTPLATE", 1, 1, 0.04, 25), new Chance("ENDER_PEARL", 1, 3, 0.2, 10));

    private Loot() {
    }

    /** What a chest in a lair of this level holds: never nothing. */
    public static List<Drop> chest(int level, boolean boss, Random r) {
        List<Drop> out = new ArrayList<>();
        for (int round = 0; round < (boss ? 2 : 1); round++) {
            roll(CHEST, level, r, out);
        }
        out.add(new Drop("IRON_INGOT", 2 + level / 10));
        return out;
    }

    /** What falls from a monster. Bosses reward everyone who fought them instead. */
    public static List<Drop> from(MonsterKind kind, int level, Random r) {
        List<Drop> out = new ArrayList<>();
        roll(carried(kind), level, r, out);
        return out;
    }

    static List<Chance> carried(MonsterKind kind) {
        return switch (kind) {
            case BANDIT -> List.of(new Chance("BREAD", 1, 2, 0.25, 1), new Chance("IRON_NUGGET", 1, 4, 0.5, 1),
                    new Chance("IRON_SWORD", 1, 1, 0.03, 1), new Chance("LEATHER", 1, 2, 0.2, 1));
            case BANDIT_ARCHER -> List.of(new Chance("ARROW", 2, 6, 0.8, 1), new Chance("STRING", 1, 2, 0.3, 1),
                    new Chance("BOW", 1, 1, 0.05, 1), new Chance("IRON_NUGGET", 1, 3, 0.3, 1));
            case BRUTE -> List.of(new Chance("IRON_INGOT", 1, 3, 0.8, 1), new Chance("COOKED_BEEF", 1, 3, 0.5, 1),
                    new Chance("IRON_AXE", 1, 1, 0.08, 1), new Chance("GOLD_INGOT", 1, 2, 0.2, 5));
            case DIRE_WOLF -> List.of(new Chance("LEATHER", 1, 2, 0.6, 1), new Chance("BONE", 1, 2, 0.6, 1),
                    new Chance("BEEF", 1, 2, 0.3, 1));
            case BANDIT_KING, GREYMAW, COLOSSUS -> List.of();
        };
    }

    private static void roll(List<Chance> table, int level, Random r, List<Drop> out) {
        for (Chance c : table) {
            if (level >= c.fromLevel && r.nextDouble() < c.odds) {
                out.add(new Drop(c.item, c.min + r.nextInt(c.max - c.min + 1)));
            }
        }
    }
}
