package dev.minigame.rpg.title;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players hold which titles, and enforces that a {@link Title#unique() unique} title
 * can be held by at most one player at a time. Awarding a unique title that is already taken fails
 * (returns {@code false}) rather than stealing it from the current holder — so "First King", once
 * granted, stays with its first recipient for good.
 *
 * <p>All state is kept in concurrent maps; awards may arrive from the main thread (a kingdom being
 * founded) or an async task, so the service is safe to touch from either.
 */
public final class TitleService {

    private final Map<UUID, Set<String>> held = new ConcurrentHashMap<>();
    private final Map<String, UUID> uniqueHolders = new ConcurrentHashMap<>();

    /**
     * Grant {@code title} to {@code player}. For a non-unique title this always succeeds (and is
     * idempotent). For a unique title it succeeds only if no one holds it yet, or the player already
     * holds it; otherwise it returns {@code false} and nothing changes.
     */
    public boolean award(UUID player, Title title) {
        if (title.unique()) {
            UUID current = uniqueHolders.putIfAbsent(title.id(), player);
            if (current != null && !current.equals(player)) {
                return false;
            }
        }
        held.computeIfAbsent(player, p -> ConcurrentHashMap.newKeySet()).add(title.id());
        return true;
    }

    public boolean has(UUID player, String titleId) {
        Set<String> titles = held.get(player);
        return titles != null && titles.contains(titleId);
    }

    public Set<String> titlesOf(UUID player) {
        Set<String> titles = held.get(player);
        return titles == null ? Set.of() : Collections.unmodifiableSet(new HashSet<>(titles));
    }

    /** The current holder of a unique title, if it has been awarded. */
    public Optional<UUID> holderOf(String uniqueTitleId) {
        return Optional.ofNullable(uniqueHolders.get(uniqueTitleId));
    }

    /** A snapshot of every player's held title ids, for persistence. */
    public Map<UUID, Set<String>> snapshot() {
        Map<UUID, Set<String>> copy = new HashMap<>();
        held.forEach((player, titles) -> copy.put(player, Set.copyOf(titles)));
        return copy;
    }

    /**
     * Reinstate a held title from storage. Unlike {@link #award}, this never refuses — the stored
     * state is authoritative — but it still records the unique-holder mapping so uniqueness holds
     * going forward.
     */
    public void restore(UUID player, String titleId) {
        held.computeIfAbsent(player, p -> ConcurrentHashMap.newKeySet()).add(titleId);
        Titles.byId(titleId).ifPresent(t -> {
            if (t.unique()) {
                uniqueHolders.putIfAbsent(titleId, player);
            }
        });
    }
}
