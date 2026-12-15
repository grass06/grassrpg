package dev.minigame.rpg.monster;

import java.util.Locale;
import java.util.Optional;

/**
 * Monsters that aren't in plain Minecraft. Each borrows an ordinary mob's mind (which is invisible)
 * and wears a body of its own: people are mannequins in a pack skin, beasts are 3D models from the
 * pack moved limb by limb.
 */
public enum MonsterKind {
    BANDIT("Bandit", Mind.ZOMBIE, 22, 4, 0.25, 1.0, "bandit", "hood", "IRON_SWORD", 1.4, null),
    BANDIT_ARCHER("Bandit Archer", Mind.SKELETON, 18, 3, 0.25, 1.0, "bandit", "hood", "BOW", 1.4, null),
    BRUTE("Bandit Brute", Mind.ZOMBIE, 48, 8, 0.21, 1.3, "brute", "horned_helm", "club", 3, null),
    DIRE_WOLF("Dire Wolf", Mind.WOLF, 20, 4, 0.32, 1.25, "wolf", null, null, 1.2, null),
    BANDIT_KING("Gorrak, the Bandit King", Mind.ZOMBIE, 320, 9, 0.26, 1.45, "bandit_king", "horned_helm", "greataxe", 25, Boss.KING),
    GREYMAW("Greymaw, Mother of Wolves", Mind.WOLF, 280, 8, 0.36, 2.2, "wolf", null, null, 25, Boss.ALPHA),
    COLOSSUS("The Moss Colossus", Mind.GOLEM, 420, 12, 0.22, 1.35, "colossus", null, null, 30, Boss.GIANT);

    /** Whose behaviour a kind borrows. */
    public enum Mind { ZOMBIE, SKELETON, WOLF, GOLEM }

    /** How a boss fights, beyond plain blows. */
    public enum Boss { KING, ALPHA, GIANT }

    private final String displayName;
    private final Mind mind;
    private final double health;
    private final double damage;
    private final double speed;
    private final double scale;
    private final String body;
    private final String hat;
    private final String weapon;
    private final double weight;
    private final Boss boss;

    MonsterKind(String displayName, Mind mind, double health, double damage, double speed, double scale, String body,
                String hat, String weapon, double weight, Boss boss) {
        this.displayName = displayName;
        this.mind = mind;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.scale = scale;
        this.body = body;
        this.hat = hat;
        this.weapon = weapon;
        this.weight = weight;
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
        return switch (this) {
            case BANDIT, BANDIT_ARCHER, BRUTE, BANDIT_KING -> "bandit";
            case DIRE_WOLF, GREYMAW -> "dire_wolf";
            case COLOSSUS -> "colossus";
        };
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
