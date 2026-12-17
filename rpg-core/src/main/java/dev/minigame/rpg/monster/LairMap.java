package dev.minigame.rpg.monster;

import java.util.Arrays;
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
        BANDIT_CAMP("Bandit camp", "a bandit camp", null),
        WOLF_DEN("Dire wolf den", "a dire wolf den", null),
        KINGS_CAMP("The Bandit King's camp", "a bandit camp", MonsterKind.BANDIT_KING),
        GREAT_DEN("Greymaw's den", "a dire wolf den", MonsterKind.GREYMAW),
        STONE_CIRCLE("The Colossus's circle", "a stone circle", MonsterKind.COLOSSUS),

        // Buildings that come with the land, under the names GrassWorld gives them, and who lives there.
        OLD_KEEP("Old keep", "an old keep", null, MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER, MonsterKind.BRUTE),
        ELVEN_TREE("Elven tree", "an elven tree", null, MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER, null),
        ELVEN_COURT("The Elven Court", "the Elven Court", MonsterKind.ELF_QUEEN, MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER, null),
        SAND_TOMB("Sand tomb", "a sand tomb", null, MonsterKind.MUMMY, MonsterKind.SCORPION, null),
        PHARAOH_TOMB("The Sunless Tomb", "the Sunless Tomb", MonsterKind.PHARAOH, MonsterKind.MUMMY, MonsterKind.MUMMY, null),
        OASIS("Raiders' oasis", "a raiders' oasis", null, MonsterKind.SAND_RAIDER, MonsterKind.BANDIT_ARCHER, MonsterKind.BRUTE),
        WITCH_HUTS("Witch huts", "the witch huts", null, MonsterKind.BOG_WITCH, MonsterKind.MIRE_WALKER, null),
        SUN_TEMPLE("Sun temple", "a sun temple", null, MonsterKind.JUNGLE_HUNTER, MonsterKind.JUNGLE_DARTER, MonsterKind.PANTHER),
        WIND_SHRINE("Wind shrine", "a wind shrine", null, MonsterKind.SKY_REAVER, MonsterKind.SKY_REAVER, null),
        FROST_HALL("Frost hall", "a frost hall", null, MonsterKind.FROST_RAIDER, MonsterKind.ICE_WOLF, MonsterKind.YETI),
        EMBER_KEEP("Ember keep", "an ember keep", null, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.MAGMA_GOLEM),
        EMBER_THRONE("The Ember Throne", "the Ember Throne", MonsterKind.EMBER_LORD, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, null),
        HOLLOW_CHAPEL("Hollow chapel", "a hollow chapel", null, MonsterKind.HOLLOW, MonsterKind.HOLLOW, null),
        OUTLAW_TOWN("Outlaw town", "an outlaw town", null, MonsterKind.OUTLAW, MonsterKind.OUTLAW_BOWMAN, MonsterKind.BRUTE),
        INFERNAL_KEEP("Infernal keep", "an infernal keep", null, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.MAGMA_GOLEM),
        GILDED_HALL("Gilded hall", "a gilded hall", null, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.BRUTE),
        SOUL_BONES("Place of bones", "a place of bones", null, MonsterKind.HOLLOW, MonsterKind.HOLLOW, null),
        PURPUR_SPIRE("Purpur spire", "a purpur spire", null, MonsterKind.VOID_KNIGHT, MonsterKind.VOID_KNIGHT, null);

        private final String displayName;
        private final String mention;
        private final MonsterKind boss;
        private final MonsterKind[] crew;

        /** @param crew those who fight up close, those who help them, and the big one or null; none for those we build ourselves */
        LairKind(String displayName, String mention, MonsterKind boss, MonsterKind... crew) {
            this.displayName = displayName;
            this.mention = mention;
            this.boss = boss;
            this.crew = crew;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<LairKind> byId(String id) {
            return Arrays.stream(values()).filter(k -> k.id().equals(id)).findFirst();
        }

        /** The boss who lives there, if any. */
        public Optional<MonsterKind> boss() {
            return Optional.ofNullable(boss);
        }

        public String displayName() {
            return displayName;
        }

        /** As in "clear out ...". */
        public String mention() {
            return mention;
        }

        /** True for buildings that come with the land, rather than lairs put up when somebody comes near. */
        public boolean building() {
            return crew.length > 0;
        }

        MonsterKind[] crew() {
            return crew;
        }

        /** The kind for a building GrassWorld calls this, if anyone lives there. */
        public static Optional<LairKind> ofBuilding(String name) {
            return Arrays.stream(values()).filter(k -> k.building() && k.name().equals(name)).findFirst();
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
