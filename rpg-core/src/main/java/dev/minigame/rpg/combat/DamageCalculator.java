package dev.minigame.rpg.combat;

/**
 * Pure combat arithmetic. Damage is skill-based but deliberately gentle: a level-1 fighter deals a
 * weapon's base damage, and a level-100 master deals roughly 4× that — enough that skill matters,
 * little enough that a beginner is never helpless. Defense gives diminishing returns and can never
 * reduce damage to zero.
 */
public final class DamageCalculator {

    /** Extra damage per level above 1, as a fraction of the weapon base. */
    private static final double LEVEL_FACTOR = 0.03; // level 100 ≈ 3.97× level 1

    private DamageCalculator() {
    }

    /** Raw attack damage before the target's defense, from melee level and a weapon's base damage. */
    public static double baseDamage(int meleeLevel, double weaponBase) {
        if (meleeLevel < 1) {
            throw new IllegalArgumentException("meleeLevel must be >= 1: " + meleeLevel);
        }
        if (weaponBase < 0) {
            throw new IllegalArgumentException("weaponBase must be >= 0: " + weaponBase);
        }
        return weaponBase * (1.0 + (meleeLevel - 1) * LEVEL_FACTOR);
    }

    /** Applies defense with diminishing returns: 100 defense halves damage, 300 quarters it, etc. */
    public static double mitigate(double rawDamage, double defense) {
        double d = Math.max(0.0, defense);
        return rawDamage * (100.0 / (100.0 + d));
    }

    /** Full hit: scale by level then mitigate by defense. */
    public static double damage(int meleeLevel, double weaponBase, double defense) {
        return mitigate(baseDamage(meleeLevel, weaponBase), defense);
    }
}
