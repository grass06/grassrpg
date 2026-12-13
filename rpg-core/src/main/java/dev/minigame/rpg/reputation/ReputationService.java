package dev.minigame.rpg.reputation;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks each player's standing with each faction (a faction id is any stable string — a kingdom's
 * id is the obvious case). Scores start at 0 (NEUTRAL), move via {@link #adjust}, and are clamped to
 * the tier range. In memory for now; persistence lands with project 5's storage pass.
 */
public final class ReputationService {

    private final Map<UUID, Map<String, Integer>> scores = new ConcurrentHashMap<>();

    public int score(UUID player, String factionId) {
        Map<String, Integer> m = scores.get(player);
        return m == null ? 0 : m.getOrDefault(factionId, 0);
    }

    /** Change a player's standing by {@code delta} (clamped), returning the new score. */
    public int adjust(UUID player, String factionId, int delta) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(factionId, "factionId");
        Map<String, Integer> m = scores.computeIfAbsent(player, p -> new ConcurrentHashMap<>());
        int updated = ReputationTier.clamp(m.getOrDefault(factionId, 0) + delta);
        m.put(factionId, updated);
        return updated;
    }

    public ReputationTier tier(UUID player, String factionId) {
        return ReputationTier.forScore(score(player, factionId));
    }

    /** All of a player's standings: faction id -> score. */
    public Map<String, Integer> standings(UUID player) {
        Map<String, Integer> m = scores.get(player);
        return m == null ? Map.of() : Map.copyOf(m);
    }
}
