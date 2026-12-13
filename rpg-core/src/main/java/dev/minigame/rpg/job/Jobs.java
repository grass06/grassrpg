package dev.minigame.rpg.job;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of the jobs that exist. The spine ships one — {@link #BAKER} — to prove the vertical;
 * cook, blacksmith, adventurer and the rest arrive with the economy/jobs project.
 */
public final class Jobs {

    public static final Job BAKER = new Job("baker", "Baker", "baking", true);

    private static final Map<String, Job> BY_ID = new LinkedHashMap<>();

    static {
        register(BAKER);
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
