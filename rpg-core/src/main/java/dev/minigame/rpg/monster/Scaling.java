package dev.minigame.rpg.monster;

/** How monsters grow with their level, and what they're worth. Pure arithmetic. */
public final class Scaling {

    public static final int MAX_LEVEL = 60;
    /** Monsters this many levels below the player are still worth the full reward. */
    private static final int WORTHWHILE = 10;

    private Scaling() {
    }

    /** The level of the wilds this far (in blocks) outside the nearest safe place. */
    public static int level(double distance, int blocksPerLevel) {
        return clamp(1 + (int) (Math.max(0, distance) / blocksPerLevel));
    }

    public static int clamp(int level) {
        return Math.max(1, Math.min(MAX_LEVEL, level));
    }

    /** How many times its usual health a monster has. */
    public static double health(int level) {
        return 1 + 0.06 * (level - 1);
    }

    /** How many times its usual damage a monster does. Explosions grow far less, or one creeper would end anybody. */
    public static double damage(int level, boolean explosion) {
        return 1 + (explosion ? 0.01 : 0.035) * (level - 1);
    }

    /**
     * Combat XP for a kill.
     *
     * @param weight how tough its kind is; 1 for a zombie
     */
    public static long xp(int level, double weight) {
        return Math.max(1, Math.round((8 + 3.0 * level) * weight));
    }

    /** Copper for a kill. */
    public static long coins(int level, double weight) {
        return Math.max(1, Math.round((2 + 0.6 * level) * weight));
    }

    /** How tough a kind of monster is, going by its usual health. */
    public static double weight(double usualHealth) {
        return Math.max(0.4, Math.min(3, usualHealth / 20));
    }

    /** The share of the reward left when someone picks on monsters far below them. */
    public static double worth(int playerLevel, int monsterLevel) {
        return Math.max(0.1, Math.min(1, 1 - 0.1 * (playerLevel - monsterLevel - WORTHWHILE)));
    }
}
