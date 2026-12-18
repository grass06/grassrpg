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
            case ELF_BLADE, ELF_ARCHER -> List.of(new Chance("ARROW", 2, 6, 0.5, 1), new Chance("GLOW_BERRIES", 1, 3, 0.4, 1),
                    new Chance("GOLD_NUGGET", 2, 6, 0.4, 1), new Chance("EMERALD", 1, 1, 0.12, 1), new Chance("BOW", 1, 1, 0.04, 1));
            case SAND_RAIDER -> List.of(new Chance("BREAD", 1, 2, 0.3, 1), new Chance("GOLD_NUGGET", 2, 6, 0.5, 1),
                    new Chance("IRON_SWORD", 1, 1, 0.04, 1), new Chance("LEATHER", 1, 2, 0.2, 1));
            case MUMMY -> List.of(new Chance("PAPER", 1, 3, 0.5, 1), new Chance("BONE", 1, 2, 0.4, 1),
                    new Chance("GOLD_INGOT", 1, 2, 0.15, 1), new Chance("LAPIS_LAZULI", 1, 4, 0.2, 1));
            case SCORPION -> List.of(new Chance("SPIDER_EYE", 1, 2, 0.6, 1), new Chance("STRING", 1, 2, 0.3, 1),
                    new Chance("ARMADILLO_SCUTE", 1, 1, 0.4, 1));
            case BOG_WITCH -> List.of(new Chance("REDSTONE", 1, 4, 0.4, 1), new Chance("GLOWSTONE_DUST", 1, 3, 0.4, 1),
                    new Chance("SLIME_BALL", 1, 3, 0.5, 1), new Chance("GLASS_BOTTLE", 1, 2, 0.4, 1), new Chance("BLAZE_ROD", 1, 1, 0.04, 1));
            case MIRE_WALKER -> List.of(new Chance("ROTTEN_FLESH", 1, 3, 0.5, 1), new Chance("CLAY_BALL", 1, 4, 0.4, 1),
                    new Chance("SLIME_BALL", 1, 1, 0.2, 1), new Chance("GOLD_NUGGET", 1, 4, 0.3, 1));
            case JUNGLE_HUNTER, JUNGLE_DARTER -> List.of(new Chance("COCOA_BEANS", 1, 3, 0.4, 1), new Chance("MELON_SLICE", 1, 3, 0.4, 1),
                    new Chance("FEATHER", 1, 3, 0.3, 1), new Chance("GOLD_NUGGET", 1, 4, 0.3, 1));
            case PANTHER, HYENA -> List.of(new Chance("LEATHER", 1, 3, 0.7, 1), new Chance("BONE", 1, 2, 0.4, 1),
                    new Chance("BEEF", 1, 1, 0.2, 1), new Chance("GOLD_NUGGET", 1, 2, 0.2, 1));
            case SKY_REAVER -> List.of(new Chance("FEATHER", 1, 4, 0.7, 1), new Chance("AMETHYST_SHARD", 1, 2, 0.4, 1),
                    new Chance("PHANTOM_MEMBRANE", 1, 1, 0.3, 1),
                    new Chance("WIND_CHARGE", 1, 3, 0.2, 1), new Chance("BREEZE_ROD", 1, 1, 0.03, 10));
            case FROST_RAIDER -> List.of(new Chance("COOKED_BEEF", 1, 2, 0.4, 1), new Chance("IRON_NUGGET", 2, 6, 0.5, 1),
                    new Chance("IRON_AXE", 1, 1, 0.05, 1), new Chance("LEATHER", 1, 2, 0.3, 1));
            case ICE_WOLF -> List.of(new Chance("LEATHER", 1, 2, 0.6, 1), new Chance("BONE", 1, 2, 0.5, 1), new Chance("SNOWBALL", 1, 4, 0.5, 1));
            case YETI -> List.of(new Chance("LEATHER", 2, 5, 0.9, 1), new Chance("PACKED_ICE", 1, 4, 0.6, 1), new Chance("DIAMOND", 1, 1, 0.08, 10));
            case EMBER_CULTIST, CINDER_MAGE -> List.of(new Chance("COAL", 1, 4, 0.5, 1), new Chance("GUNPOWDER", 1, 2, 0.3, 1),
                    new Chance("GOLD_NUGGET", 2, 6, 0.4, 1), new Chance("BLAZE_POWDER", 1, 2, 0.15, 1), new Chance("BLAZE_ROD", 1, 1, 0.04, 1));
            case MAGMA_GOLEM -> List.of(new Chance("MAGMA_CREAM", 1, 3, 0.7, 1), new Chance("OBSIDIAN", 1, 3, 0.5, 1),
                    new Chance("GOLD_INGOT", 1, 3, 0.4, 1), new Chance("DIAMOND", 1, 1, 0.08, 10));
            case HOLLOW -> List.of(new Chance("BONE", 1, 3, 0.5, 1), new Chance("INK_SAC", 1, 2, 0.3, 1), new Chance("CANDLE", 1, 1, 0.2, 1),
                    new Chance("EXPERIENCE_BOTTLE", 1, 1, 0.25, 1), new Chance("GOLD_NUGGET", 1, 3, 0.3, 1));
            case OUTLAW, OUTLAW_BOWMAN -> List.of(new Chance("GOLD_NUGGET", 1, 5, 0.5, 1), new Chance("COOKED_BEEF", 1, 2, 0.3, 1),
                    new Chance("ARROW", 2, 5, 0.3, 1), new Chance("RAW_COPPER", 1, 3, 0.3, 1));
            case ROCK_TROLL -> List.of(new Chance("RAW_IRON", 1, 4, 0.8, 1), new Chance("FLINT", 1, 3, 0.5, 1), new Chance("EMERALD", 1, 2, 0.3, 1),
                    new Chance("DIAMOND", 1, 1, 0.08, 10));
            case VOID_KNIGHT -> List.of(new Chance("ENDER_PEARL", 1, 2, 0.5, 1), new Chance("OBSIDIAN", 1, 2, 0.4, 1), new Chance("DIAMOND", 1, 1, 0.1, 10),
                    new Chance("CHORUS_FRUIT", 1, 3, 0.4, 1));
            case SOLDIER, KNIGHT -> List.of(new Chance("BREAD", 1, 2, 0.35, 1), new Chance("IRON_INGOT", 1, 2, 0.3, 1),
                    new Chance("GOLD_NUGGET", 1, 5, 0.4, 1), new Chance("IRON_SWORD", 1, 1, 0.04, 1), new Chance("SHIELD", 1, 1, 0.04, 1));
            case LONGBOWMAN -> List.of(new Chance("ARROW", 2, 8, 0.8, 1), new Chance("BREAD", 1, 1, 0.25, 1),
                    new Chance("GOLD_NUGGET", 1, 4, 0.35, 1), new Chance("BOW", 1, 1, 0.04, 1));
            case CAPTAIN, CROWNED_HEAD, BANDIT_KING, GREYMAW, COLOSSUS, ELF_QUEEN, PHARAOH, EMBER_LORD -> List.of();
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
