package dev.minigame.rpg.monster;

import org.bukkit.Sound;

/** What monsters sound like when they're hurt. Those not named here are people, or sound like the mob behind them. */
final class Voices {

    private Voices() {
    }

    /** True if the mob behind it should keep quiet, because its own voice would give it away. */
    static boolean own(MonsterKind kind) {
        return kind.person() || hurt(kind) != null;
    }

    static Sound hurt(MonsterKind kind) {
        return switch (kind) {
            case MUMMY, PHARAOH -> Sound.ENTITY_HUSK_HURT;
            case MIRE_WALKER -> Sound.ENTITY_DROWNED_HURT;
            case BOG_WITCH -> Sound.ENTITY_WITCH_HURT;
            case VOID_KNIGHT -> Sound.ENTITY_ENDERMAN_HURT;
            case SCORPION -> Sound.ENTITY_SPIDER_HURT;
            case PANTHER -> Sound.ENTITY_OCELOT_HURT;
            case YETI -> Sound.ENTITY_POLAR_BEAR_HURT;
            case ROCK_TROLL -> Sound.ENTITY_RAVAGER_HURT;
            default -> kind.person() ? Sound.ENTITY_PLAYER_HURT : null;
        };
    }

    static Sound death(MonsterKind kind) {
        return switch (kind) {
            case MUMMY, PHARAOH -> Sound.ENTITY_HUSK_DEATH;
            case MIRE_WALKER -> Sound.ENTITY_DROWNED_DEATH;
            case BOG_WITCH -> Sound.ENTITY_WITCH_DEATH;
            case VOID_KNIGHT -> Sound.ENTITY_ENDERMAN_DEATH;
            case SCORPION -> Sound.ENTITY_SPIDER_DEATH;
            case PANTHER -> Sound.ENTITY_OCELOT_DEATH;
            case YETI -> Sound.ENTITY_POLAR_BEAR_DEATH;
            case ROCK_TROLL -> Sound.ENTITY_RAVAGER_DEATH;
            default -> kind.person() ? Sound.ENTITY_PLAYER_DEATH : null;
        };
    }
}
