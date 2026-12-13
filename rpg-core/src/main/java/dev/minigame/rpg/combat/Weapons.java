package dev.minigame.rpg.combat;

import org.bukkit.Material;

/**
 * Maps a held item to its base melee damage. Bare fists do a little; swords do the most, axes a
 * touch less. Deliberately coarse for now — full weapon stats arrive with the economy/items work.
 */
public final class Weapons {

    public static final double FIST_BASE = 2.0;

    private Weapons() {
    }

    public static double baseDamage(Material material) {
        return switch (material) {
            case WOODEN_SWORD, GOLDEN_SWORD -> 4.0;
            case STONE_SWORD -> 5.0;
            case IRON_SWORD -> 6.0;
            case DIAMOND_SWORD -> 7.0;
            case NETHERITE_SWORD -> 8.0;
            case WOODEN_AXE, GOLDEN_AXE -> 3.0;
            case STONE_AXE -> 4.0;
            case IRON_AXE -> 5.0;
            case DIAMOND_AXE -> 6.0;
            case NETHERITE_AXE -> 7.0;
            default -> FIST_BASE;
        };
    }
}
