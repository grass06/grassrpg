package dev.minigame.rpg.combat;

import dev.minigame.rpg.job.Job;
import dev.minigame.rpg.job.Jobs;

import java.util.Optional;

/**
 * What sets each combat job apart in a fight. All of it only counts against monsters: fights between
 * players stay as they are in plain Minecraft, so a high level can't be turned on newcomers.
 */
public enum CombatClass {
    WARRIOR(Jobs.WARRIOR, CombatStyle.MELEE, "Whirlwind", 10, "any sword, axe or mace",
            "Whirlwind strikes every monster around you. Shrugs off 10-30% of the harm monsters do."),
    ARCHER(Jobs.ARCHER, CombatStyle.RANGED, "Volley", 8, "a bow or crossbow",
            "Volley looses five arrows for the price of one. Shots from afar hit up to 25% harder."),
    MAGE(Jobs.MAGE, CombatStyle.MAGIC, "Flame Burst", 10, "a stick, blaze rod or breeze rod as a staff",
            "Left-click with a staff to cast bolts that leap to a second monster. Flame Burst explodes where you look."),
    CLERIC(Jobs.CLERIC, CombatStyle.MELEE, "Blessing", 14, "any sword, axe or mace",
            "Blessing heals you and everyone near, and sears the undead. Every kill mends a heart.");

    /** A job's own style hits this much harder. */
    static final double TRAINED = 1.2;
    /** Clerics against the undead. */
    static final double SMITE = 1.4;
    private static final double FAR_FROM = 8;
    private static final double FAR_BONUS = 0.25;

    private final Job job;
    private final CombatStyle style;
    private final String ability;
    private final int cooldownSeconds;
    private final String weapons;
    private final String description;

    CombatClass(Job job, CombatStyle style, String ability, int cooldownSeconds, String weapons, String description) {
        this.job = job;
        this.style = style;
        this.ability = ability;
        this.cooldownSeconds = cooldownSeconds;
        this.weapons = weapons;
        this.description = description;
    }

    public static Optional<CombatClass> of(String jobId) {
        for (CombatClass c : values()) {
            if (c.job.id().equals(jobId)) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    /** The skill a blow trains: the style's own, except that a cleric's blows are acts of faith. */
    public static String skillFor(CombatClass who, CombatStyle style) {
        return who != null && who.style == style ? who.job.skillId() : style.skillId();
    }

    /**
     * How much harder a player hits a monster than plain Minecraft has it.
     *
     * @param who      the player's combat job, or null
     * @param level    their level in {@link #skillFor}
     * @param distance blocks between them and the monster
     */
    public static double damageMultiplier(CombatClass who, CombatStyle style, int level, double distance, boolean undead) {
        double m = DamageCalculator.baseDamage(level, 1.0);
        if (who == null || who.style != style) {
            return m;
        }
        m *= who == CLERIC && undead ? SMITE : TRAINED;
        if (who == ARCHER) {
            m *= 1 + Math.max(0, Math.min(FAR_BONUS, (distance - FAR_FROM) * 0.01));
        }
        return m;
    }

    /** The share of a monster's blow a player of this job feels. */
    public static double harmTaken(CombatClass who, int level) {
        return who == WARRIOR ? 1 - Math.min(0.30, 0.10 + 0.002 * level) : 1;
    }

    /** Health (2 = one heart) a Blessing restores. */
    public static double blessing(int level) {
        return Math.min(16, 5 + 0.15 * level);
    }

    public Job job() {
        return job;
    }

    public CombatStyle style() {
        return style;
    }

    public String ability() {
        return ability;
    }

    public int cooldownSeconds() {
        return cooldownSeconds;
    }

    public String weapons() {
        return weapons;
    }

    public String description() {
        return description;
    }
}
