package dev.minigame.rpg.monster;

import java.util.Locale;
import java.util.Optional;

/**
 * Monsters that aren't in plain Minecraft. Each borrows an ordinary mob's mind (which is invisible)
 * and wears a body of its own: people are mannequins in a pack skin, beasts are 3D models from the
 * pack moved limb by limb.
 */
public enum MonsterKind {
    BANDIT("Bandit", "bandit", Mind.ZOMBIE, 22, 4, 0.25, 1.0, "bandit", "hood", "IRON_SWORD", 1.4, null, null),
    BANDIT_ARCHER("Bandit Archer", "bandit", Mind.SKELETON, 18, 3, 0.25, 1.0, "bandit", "hood", "BOW", 1.4, null, null),
    BRUTE("Bandit Brute", "bandit", Mind.ZOMBIE, 48, 8, 0.21, 1.3, "brute", "horned_helm", "club", 3, null, null),
    DIRE_WOLF("Dire Wolf", "dire_wolf", Mind.WOLF, 20, 4, 0.32, 1.25, "wolf", null, null, 1.2, null, null),

    ELF_BLADE("Elven Blade", "elf", Mind.ZOMBIE, 24, 5, 0.29, 1.0, "elf", "elf_ears", "elf_blade", 1.7, null, null),
    ELF_ARCHER("Elven Archer", "elf", Mind.SKELETON, 20, 4, 0.28, 1.0, "elf", "elf_ears", "BOW", 1.7, Sting.SLOW, null),
    SAND_RAIDER("Sand Raider", "sand_raider", Mind.ZOMBIE, 24, 5, 0.27, 1.0, "sand_raider", "turban", "scimitar", 1.5, null, null),
    MUMMY("Mummy", "mummy", Mind.ZOMBIE, 34, 5, 0.2, 1.05, "mummy", null, null, 1.7, Sting.WEAK, null),
    SCORPION("Giant Scorpion", "scorpion", Mind.WOLF, 22, 4, 0.28, 1.1, "scorpion", null, null, 1.5, Sting.POISON, null),
    BOG_WITCH("Bog Witch", "bog_witch", Mind.SKELETON, 22, 4, 0.24, 1.0, "bog_witch", "witch_hat", "bog_staff", 1.9, Sting.POISON, null),
    MIRE_WALKER("Mire Walker", "mire_walker", Mind.ZOMBIE, 30, 5, 0.21, 1.05, "mire_dead", null, null, 1.5, Sting.SLOW, null),
    JUNGLE_HUNTER("Jungle Hunter", "jungle_hunter", Mind.ZOMBIE, 24, 5, 0.28, 1.0, "hunter", "skull_mask", "spear", 1.6, null, null),
    JUNGLE_DARTER("Jungle Darter", "jungle_hunter", Mind.SKELETON, 18, 3, 0.28, 1.0, "hunter", "skull_mask", "BOW", 1.6, Sting.POISON, null),
    PANTHER("Night Panther", "panther", Mind.WOLF, 22, 5, 0.36, 1.2, "panther", null, null, 1.5, null, null),
    SKY_REAVER("Sky Reaver", "sky_reaver", Mind.ZOMBIE, 26, 5, 0.29, 1.0, "sky_reaver", "winged_helm", "spear", 1.8, Sting.TOSS, null),
    FROST_RAIDER("Frost Raider", "frost_raider", Mind.ZOMBIE, 30, 5, 0.25, 1.1, "frost_raider", "fur_helm", "frost_axe", 1.8, Sting.SLOW, null),
    ICE_WOLF("Ice Wolf", "ice_wolf", Mind.WOLF, 22, 4, 0.33, 1.25, "icewolf", null, null, 1.4, Sting.SLOW, null),
    YETI("Yeti", "yeti", Mind.GOLEM, 80, 9, 0.23, 0.85, "yeti", null, null, 4, Sting.SLOW, null),
    EMBER_CULTIST("Ember Cultist", "ember_cultist", Mind.ZOMBIE, 26, 5, 0.26, 1.0, "ember", "ember_hood", "scimitar", 1.7, Sting.FIRE, null),
    CINDER_MAGE("Cinder Mage", "ember_cultist", Mind.SKELETON, 22, 5, 0.24, 1.0, "ember", "ember_hood", "fire_staff", 2, Sting.FIRE, null),
    MAGMA_GOLEM("Magma Golem", "magma_golem", Mind.GOLEM, 90, 10, 0.2, 0.85, "magma", null, null, 4.5, Sting.FIRE, null),
    HOLLOW("Hollow One", "hollow", Mind.ZOMBIE, 26, 5, 0.27, 1.15, "hollow", null, null, 1.7, Sting.DARK, null),
    OUTLAW("Outlaw", "outlaw", Mind.ZOMBIE, 24, 5, 0.26, 1.0, "outlaw", "wide_hat", "IRON_AXE", 1.5, null, null),
    OUTLAW_BOWMAN("Outlaw Bowman", "outlaw", Mind.SKELETON, 20, 4, 0.26, 1.0, "outlaw", "wide_hat", "BOW", 1.5, null, null),
    HYENA("Hyena", "hyena", Mind.WOLF, 16, 4, 0.34, 1.05, "hyena", null, null, 1.1, null, null),
    ROCK_TROLL("Rock Troll", "rock_troll", Mind.GOLEM, 85, 9, 0.21, 0.85, "troll", null, null, 4, null, null),
    VOID_KNIGHT("Void Knight", "void_knight", Mind.ZOMBIE, 36, 6, 0.27, 1.1, "void_knight", "void_helm", "void_blade", 2.4, Sting.DARK, null),

    // Those who fight for the kingdoms that were always there.
    SOLDIER("Soldier", "soldier", Mind.ZOMBIE, 26, 5, 0.26, 1.0, "soldier", "kettle_helm", "IRON_SWORD", 1.6, null, null),
    LONGBOWMAN("Longbowman", "soldier", Mind.SKELETON, 20, 4, 0.26, 1.0, "soldier", "hood", "BOW", 1.6, null, null),
    KNIGHT("Knight", "soldier", Mind.ZOMBIE, 52, 7, 0.24, 1.08, "knight", null, "greataxe", 3, null, null),

    BANDIT_KING("Gorrak, the Bandit King", "bandit", Mind.ZOMBIE, 320, 9, 0.26, 1.45, "bandit_king", "horned_helm", "greataxe", 25, null, Boss.KING),
    GREYMAW("Greymaw, Mother of Wolves", "dire_wolf", Mind.WOLF, 280, 8, 0.36, 2.2, "wolf", null, null, 25, null, Boss.ALPHA),
    COLOSSUS("The Moss Colossus", "colossus", Mind.GOLEM, 420, 12, 0.22, 1.35, "colossus", null, null, 30, null, Boss.GIANT),
    ELF_QUEEN("Sylwen, Queen of Elderwood", "elf", Mind.ZOMBIE, 320, 8, 0.3, 1.2, "elf_queen", "antler_crown", "elf_blade", 28, Sting.SLOW, Boss.QUEEN),
    PHARAOH("Ankhotep, the Sunless King", "mummy", Mind.ZOMBIE, 360, 9, 0.23, 1.3, "pharaoh", "nemes", "sun_staff", 28, Sting.WEAK, Boss.PHARAOH),
    EMBER_LORD("Vharok, Lord of Embers", "ember_cultist", Mind.ZOMBIE, 420, 10, 0.25, 1.5, "ember_lord", "burning_crown", "ember_sword", 32, Sting.FIRE, Boss.EMBER),
    CAPTAIN("Captain of the Guard", "soldier", Mind.ZOMBIE, 170, 8, 0.26, 1.15, "captain", null, "DIAMOND_SWORD", 12, null, Boss.CAPTAIN),
    CROWNED_HEAD("The Crown", "soldier", Mind.ZOMBIE, 400, 10, 0.26, 1.3, "war_king", "crown", "greataxe", 34, null, Boss.CROWN);

    /** Whose behaviour a kind borrows. */
    public enum Mind { ZOMBIE, SKELETON, WOLF, GOLEM }

    /** How a boss fights, beyond plain blows. */
    public enum Boss { KING, ALPHA, GIANT, QUEEN, PHARAOH, EMBER, CAPTAIN, CROWN }

    /** What some of its blows do besides hurting. */
    public enum Sting { FIRE, SLOW, POISON, WEAK, DARK, TOSS }

    private final String displayName;
    private final String prey;
    private final Mind mind;
    private final double health;
    private final double damage;
    private final double speed;
    private final double scale;
    private final String body;
    private final String hat;
    private final String weapon;
    private final double weight;
    private final Sting sting;
    private final Boss boss;

    MonsterKind(String displayName, String prey, Mind mind, double health, double damage, double speed, double scale, String body,
                String hat, String weapon, double weight, Sting sting, Boss boss) {
        this.displayName = displayName;
        this.prey = prey;
        this.mind = mind;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.scale = scale;
        this.body = body;
        this.hat = hat;
        this.weapon = weapon;
        this.weight = weight;
        this.sting = sting;
        this.boss = boss;
    }

    public static Optional<MonsterKind> byId(String id) {
        for (MonsterKind k : values()) {
            if (k.id().equalsIgnoreCase(id)) {
                return Optional.of(k);
            }
        }
        return Optional.empty();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What a hunt for this kind is called: every kind of bandit counts as a bandit. */
    public String prey() {
        return prey;
    }

    /** Throws magic with a staff, though its mind believes it's shooting a bow. */
    public boolean caster() {
        return mind == Mind.SKELETON && !"BOW".equals(weapon);
    }

    /** What some of its blows do besides hurting, or null. */
    public Sting sting() {
        return sting;
    }

    /** Wears a mannequin, rather than a model of separate limbs. */
    public boolean person() {
        return mind == Mind.ZOMBIE || mind == Mind.SKELETON;
    }

    public boolean isBoss() {
        return boss != null;
    }

    public String displayName() {
        return displayName;
    }

    public Mind mind() {
        return mind;
    }

    public double health() {
        return health;
    }

    public double damage() {
        return damage;
    }

    public double speed() {
        return speed;
    }

    public double scale() {
        return scale;
    }

    /** The skin under {@code entity/monster/}, or the {@link Skeleton} of a beast. */
    public String body() {
        return body;
    }

    /** A model under {@code hat/}, or null. */
    public String hat() {
        return hat;
    }

    /** An item (upper case) or a model under {@code weapon/} (lower case), or null. */
    public String weapon() {
        return weapon;
    }

    public double weight() {
        return weight;
    }

    public Boss boss() {
        return boss;
    }
}
