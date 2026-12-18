package dev.minigame.rpg.monster;

import org.bukkit.Material;

/**
 * The shape of a boss fight: three stages by health, and the trial each later stage opens with. Kept
 * free of the server so the numbers can be checked on their own.
 */
public final class BossStages {

    /** Something the players have to do, not just survive. */
    public enum Trial {
        /** The boss can't be hurt, and heals, while the wards around it stand. */
        WARDS,
        /** The boss casts something terrible unless enough blows land in time. */
        SPELL,
        /** A blow lands everywhere around the boss but in a few marked circles. */
        SAFE
    }

    /** What happens when a spell isn't stopped. */
    public enum Backlash { HEAL, HELP, BLAST }

    /** The trial opening a stage, with what it's called and looks like. */
    public record Opening(Trial trial, String name, Material look, Backlash backlash) {
    }

    /** Blows a ward takes before it breaks. */
    public static final int WARD_HITS = 4;
    /** How long a spell takes to cast, in ticks. */
    public static final int SPELL_TICKS = 120;
    /** How long the safe ground is marked before the blow, in ticks. */
    public static final int SAFE_TICKS = 70;
    /** How long a boss reels after its wards break or its spell is stopped, in ticks. */
    public static final int STUN_TICKS = 80;
    /** How much harder a reeling boss is hit. */
    public static final double STUNNED_HARM = 1.5;

    private BossStages() {
    }

    /** 1 at full health, 2 below two thirds, 3 below one third. */
    public static int stage(double healthShare) {
        return healthShare < 0.34 ? 3 : healthShare < 0.67 ? 2 : 1;
    }

    /** How many wards go up for this many fighters. */
    public static int wards(int fighters) {
        return Math.min(5, 2 + Math.max(1, fighters));
    }

    /** How many blows stop a spell, for this many fighters. */
    public static int spellHits(int fighters) {
        return Math.min(14, 5 + 3 * (Math.max(1, fighters) - 1));
    }

    /** The trial that opens {@code stage} (2 or 3) of this boss's fight. */
    public static Opening opening(MonsterKind.Boss boss, int stage) {
        boolean second = stage == 2;
        return switch (boss) {
            case KING -> second ? wards("War Drum", Material.NOTE_BLOCK) : spell("Rallying Cry", Backlash.HEAL);
            case ALPHA -> second ? spell("Blood Howl", Backlash.HELP) : safe("Stampede");
            case GIANT -> second ? wards("Moss Heart", Material.MOSS_BLOCK) : safe("Rockfall");
            case QUEEN -> second ? wards("Heartwood Sapling", Material.FLOWERING_AZALEA) : spell("Wrath of the Wood", Backlash.BLAST);
            case PHARAOH -> second ? safe("Sandstorm") : wards("Canopic Jar", Material.DECORATED_POT);
            case EMBER -> second ? safe("Eruption") : spell("Inferno", Backlash.BLAST);
            case CAPTAIN -> second ? spell("Call the Garrison", Backlash.HELP) : safe("Arrow Storm");
            case CROWN -> second ? wards("Royal Standard", Material.RED_BANNER) : spell("Judgement", Backlash.BLAST);
        };
    }

    private static Opening wards(String name, Material look) {
        return new Opening(Trial.WARDS, name, look, null);
    }

    private static Opening spell(String name, Backlash backlash) {
        return new Opening(Trial.SPELL, name, null, backlash);
    }

    private static Opening safe(String name) {
        return new Opening(Trial.SAFE, name, null, null);
    }
}
