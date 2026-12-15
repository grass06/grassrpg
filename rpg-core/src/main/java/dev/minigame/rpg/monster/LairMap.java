package dev.minigame.rpg.monster;

import java.util.Locale;
import java.util.Optional;

/**
 * Where lairs may be. The world is cut into squares with one lair each; which kind it is and where it
 * could stand follow from the world's seed, so quests can point at lairs nobody has seen yet.
 */
public final class LairMap {

    public static final int SQUARE = 320;
    /** Places to try in a square before giving up on it. */
    public static final int TRIES = 24;
    private static final int EDGE = 40;

    public enum LairKind {
        BANDIT_CAMP, WOLF_DEN, KINGS_CAMP, GREAT_DEN, STONE_CIRCLE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The boss who lives there, if any. */
        public Optional<MonsterKind> boss() {
            return Optional.ofNullable(switch (this) {
                case KINGS_CAMP -> MonsterKind.BANDIT_KING;
                case GREAT_DEN -> MonsterKind.GREYMAW;
                case STONE_CIRCLE -> MonsterKind.COLOSSUS;
                case BANDIT_CAMP, WOLF_DEN -> null;
            });
        }

        public String displayName() {
            return switch (this) {
                case BANDIT_CAMP -> "Bandit camp";
                case WOLF_DEN -> "Dire wolf den";
                case KINGS_CAMP -> "The Bandit King's camp";
                case GREAT_DEN -> "Greymaw's den";
                case STONE_CIRCLE -> "The Colossus's circle";
            };
        }
    }

    public record Square(int x, int z) {
        public static Square at(int blockX, int blockZ) {
            return new Square(Math.floorDiv(blockX, SQUARE), Math.floorDiv(blockZ, SQUARE));
        }
    }

    public record Spot(int x, int z) {
    }

    private LairMap() {
    }

    public static LairKind kind(long seed, Square s) {
        int roll = (int) (mix(seed, s, 99) % 100);
        return roll < 45 ? LairKind.BANDIT_CAMP : roll < 70 ? LairKind.WOLF_DEN
                : roll < 80 ? LairKind.KINGS_CAMP : roll < 90 ? LairKind.GREAT_DEN : LairKind.STONE_CIRCLE;
    }

    /** The n-th place to try in a square. */
    public static Spot spot(long seed, Square s, int attempt) {
        int room = SQUARE - 2 * EDGE;
        return new Spot(s.x * SQUARE + EDGE + (int) (mix(seed, s, 2 * attempt) % room),
                s.z * SQUARE + EDGE + (int) (mix(seed, s, 2 * attempt + 1) % room));
    }

    /** Never negative. */
    private static long mix(long seed, Square s, int salt) {
        long h = seed ^ s.x * 0x9E3779B97F4A7C15L ^ s.z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h = (h ^ h >>> 33) * 0xFF51AFD7ED558CCDL;
        h = (h ^ h >>> 33) * 0xC4CEB9FE1A85EC53L;
        return (h ^ h >>> 33) & Long.MAX_VALUE;
    }
}
