package dev.minigame.rpg.job;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of the jobs that exist. Trades (production jobs) have a crafting skill and a recipe ladder
 * in {@link dev.minigame.rpg.craft.Recipes}; combat jobs fight, see
 * {@link dev.minigame.rpg.combat.CombatClass}. A player can have one of each.
 */
public final class Jobs {

    public static final Job BAKER = new Job("baker", "Baker", "baking", true);
    public static final Job COOK = new Job("cook", "Cook", "cooking", true);
    public static final Job BLACKSMITH = new Job("blacksmith", "Blacksmith", "smithing", true);
    public static final Job CARPENTER = new Job("carpenter", "Carpenter", "woodworking", true);
    public static final Job TAILOR = new Job("tailor", "Tailor", "tailoring", true);

    public static final Job WARRIOR = new Job("warrior", "Warrior", "melee", false);
    public static final Job ARCHER = new Job("archer", "Archer", "archery", false);
    public static final Job MAGE = new Job("mage", "Mage", "magic", false);
    public static final Job CLERIC = new Job("cleric", "Cleric", "faith", false);

    private static final Map<String, Job> BY_ID = new LinkedHashMap<>();

    static {
        register(BAKER);
        register(COOK);
        register(BLACKSMITH);
        register(CARPENTER);
        register(TAILOR);
        register(WARRIOR);
        register(ARCHER);
        register(MAGE);
        register(CLERIC);
    }

    private Jobs() {
    }

    private static void register(Job job) {
        BY_ID.put(job.id(), job);
    }

    public static Optional<Job> byId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id.toLowerCase(Locale.ROOT)));
    }

    public static Collection<Job> all() {
        return BY_ID.values();
    }
}
