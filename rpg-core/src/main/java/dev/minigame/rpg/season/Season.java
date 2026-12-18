package dev.minigame.rpg.season;

import dev.minigame.rpg.monster.MonsterKind;

import java.time.LocalDate;
import java.util.List;

/**
 * The four seasons of the year, each with its own festival: a token monsters drop, a hat to earn with
 * them, and the horde that invades cities while it lasts. Which one is on goes by the real calendar,
 * winter being December to February.
 */
public enum Season {
    WINTER("Frostfall", "❄", "Frost Shard", "PRISMARINE_CRYSTALS", "fur_helm", "Frostfall Fur Cap",
            List.of(MonsterKind.FROST_RAIDER, MonsterKind.ICE_WOLF, MonsterKind.FROST_RAIDER), MonsterKind.YETI, MonsterKind.GREYMAW,
            "Raiders come down from the frozen north."),
    SPRING("Bloomtide", "✿", "Bloom Petal", "PINK_PETALS", "antler_crown", "Bloomtide Antler Crown",
            List.of(MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER, MonsterKind.DIRE_WOLF), MonsterKind.ELF_BLADE, MonsterKind.ELF_QUEEN,
            "The old forest wakes, and wants its land back."),
    SUMMER("Midsummer Blaze", "☀", "Sun Ember", "SUNFLOWER", "straw_hat", "Midsummer Straw Hat",
            List.of(MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.EMBER_CULTIST), MonsterKind.MAGMA_GOLEM, MonsterKind.EMBER_LORD,
            "The ember cult marches under the burning sun."),
    AUTUMN("Harvest Moon", "☾", "Moon Seed", "PUMPKIN_SEEDS", "witch_hat", "Harvest Moon Witch Hat",
            List.of(MonsterKind.HOLLOW, MonsterKind.MIRE_WALKER, MonsterKind.BOG_WITCH), MonsterKind.HOLLOW, MonsterKind.PHARAOH,
            "The dead rise to take the harvest.");

    /** The season on a day, and when it began and ends. {@code id} tells one year's apart from the next. */
    public record Time(Season season, LocalDate start, LocalDate end, String id) {
        /** Whole days left, counting today. */
        public long daysLeft(LocalDate today) {
            return Math.max(1, end.toEpochDay() - today.toEpochDay());
        }
    }

    private final String festival;
    private final String symbol;
    private final String token;
    private final String tokenItem;
    private final String hat;
    private final String hatName;
    private final List<MonsterKind> horde;
    private final MonsterKind brute;
    private final MonsterKind boss;
    private final String story;

    Season(String festival, String symbol, String token, String tokenItem, String hat, String hatName,
           List<MonsterKind> horde, MonsterKind brute, MonsterKind boss, String story) {
        this.festival = festival;
        this.symbol = symbol;
        this.token = token;
        this.tokenItem = tokenItem;
        this.hat = hat;
        this.hatName = hatName;
        this.horde = horde;
        this.brute = brute;
        this.boss = boss;
        this.story = story;
    }

    public static Time at(LocalDate day) {
        int m = day.getMonthValue();
        int y = day.getYear();
        Season s = m == 12 || m <= 2 ? WINTER : m <= 5 ? SPRING : m <= 8 ? SUMMER : AUTUMN;
        int startYear = s == WINTER && m <= 2 ? y - 1 : y;
        int startMonth = switch (s) {
            case WINTER -> 12;
            case SPRING -> 3;
            case SUMMER -> 6;
            case AUTUMN -> 9;
        };
        LocalDate start = LocalDate.of(startYear, startMonth, 1);
        return new Time(s, start, start.plusMonths(3), s.name().toLowerCase() + "_" + startYear);
    }

    public String festival() {
        return festival;
    }

    public String symbol() {
        return symbol;
    }

    /** What its tokens are called. */
    public String token() {
        return token;
    }

    /** The Bukkit material its tokens are made of. */
    public String tokenItem() {
        return tokenItem;
    }

    /** The pack model of its hat, under {@code grassrpg:hat/}. */
    public String hat() {
        return hat;
    }

    public String hatName() {
        return hatName;
    }

    /** Who makes up an invading horde. */
    public List<MonsterKind> horde() {
        return horde;
    }

    /** The big one in a horde's later waves. */
    public MonsterKind brute() {
        return brute;
    }

    /** Who leads the last wave. */
    public MonsterKind boss() {
        return boss;
    }

    public String story() {
        return story;
    }
}
