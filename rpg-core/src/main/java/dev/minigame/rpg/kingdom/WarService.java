package dev.minigame.rpg.kingdom;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages wars between kingdoms. Enforces the rules that span wars: a kingdom cannot declare war on
 * itself, and two kingdoms cannot have more than one ongoing war between them at a time. Individual
 * state transitions (activate, end) are delegated to the {@link War} they act on.
 */
public final class WarService {

    private final Map<UUID, War> byId = new ConcurrentHashMap<>();

    /**
     * Declare war from {@code attacker} on {@code defender}. Fails if the two are the same kingdom,
     * or if an ongoing war already exists between them (in either direction). The new war starts in
     * {@link WarState#DECLARED}.
     */
    public synchronized War declare(UUID attacker, UUID defender) {
        Objects.requireNonNull(attacker, "attacker");
        Objects.requireNonNull(defender, "defender");
        if (attacker.equals(defender)) {
            throw new IllegalArgumentException("a kingdom cannot go to war with itself");
        }
        if (ongoingWarBetween(attacker, defender).isPresent()) {
            throw new IllegalStateException("those kingdoms are already at war");
        }
        War war = new War(UUID.randomUUID(), attacker, defender);
        byId.put(war.id(), war);
        return war;
    }

    public synchronized void activate(UUID warId) {
        require(warId).activate();
    }

    public synchronized void end(UUID warId, WarOutcome outcome) {
        require(warId).end(outcome);
    }

    public Optional<War> byId(UUID warId) {
        return Optional.ofNullable(byId.get(warId));
    }

    /** The ongoing (not yet ended) war between two kingdoms, in either direction, if any. */
    public Optional<War> ongoingWarBetween(UUID a, UUID b) {
        return byId.values().stream()
                .filter(War::isOngoing)
                .filter(w -> w.involves(a) && w.involves(b))
                .findFirst();
    }

    /** All wars a kingdom is currently fighting (declared or active). */
    public List<War> ongoingWarsOf(UUID kingdomId) {
        List<War> result = new ArrayList<>();
        for (War war : byId.values()) {
            if (war.isOngoing() && war.involves(kingdomId)) {
                result.add(war);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public Collection<War> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    private War require(UUID warId) {
        War war = byId.get(warId);
        if (war == null) {
            throw new IllegalArgumentException("no such war: " + warId);
        }
        return war;
    }
}
