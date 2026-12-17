package dev.minigame.rpg.kingdom;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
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

    /** Points needed to win a war outright. */
    public static final int SCORE_TO_WIN = 10;
    /** Points for an ordinary kill of an enemy member. */
    public static final int KILL_POINTS = 1;
    /** Points for slaying the enemy kingdom's founder. */
    public static final int FOUNDER_KILL_POINTS = 3;

    private final Map<UUID, War> byId = new ConcurrentHashMap<>();
    /** By war, the kingdom that last offered a truce. */
    private final Map<UUID, UUID> truces = new HashMap<>();

    /** A scored kill: the war, the points it earned, and whether it decided the war. */
    public record KillResult(War war, UUID scorer, int points, boolean decided) {
    }

    /**
     * Scores a kill of a {@code victimKingdom} member by a {@code killerKingdom} member. Only counts in
     * an ACTIVE war between the two. The first side to reach {@link #SCORE_TO_WIN} wins, ending the war.
     */
    public synchronized Optional<KillResult> recordKill(UUID killerKingdom, UUID victimKingdom, boolean founderKilled) {
        Optional<War> war = ongoingWarBetween(killerKingdom, victimKingdom)
                .filter(w -> w.state() == WarState.ACTIVE);
        if (war.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(score(war.get(), killerKingdom, founderKilled ? FOUNDER_KILL_POINTS : KILL_POINTS));
    }

    /** {@code points} for one side of a war that's being fought, which may decide it. */
    public synchronized KillResult score(War w, UUID killerKingdom, int points) {
        if (w.state() != WarState.ACTIVE) {
            throw new IllegalStateException("nobody is fighting this war");
        }
        w.addScore(killerKingdom, points);
        boolean decided = w.scoreOf(killerKingdom) >= SCORE_TO_WIN;
        if (decided) {
            w.end(w.attacker().equals(killerKingdom) ? WarOutcome.ATTACKER_VICTORY : WarOutcome.DEFENDER_VICTORY);
        }
        return new KillResult(w, killerKingdom, points, decided);
    }

    /** {@code loser} yields: the war ends as a victory for the other side. */
    public synchronized void surrender(UUID warId, UUID loser) {
        War w = require(warId);
        if (!w.involves(loser)) {
            throw new IllegalArgumentException("that kingdom is not part of this war");
        }
        w.end(w.attacker().equals(loser) ? WarOutcome.DEFENDER_VICTORY : WarOutcome.ATTACKER_VICTORY);
    }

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

    /** {@code kingdom} takes up the challenge, which only the side it was declared on can do. */
    public synchronized void accept(UUID warId, UUID kingdom) {
        War w = require(warId);
        if (!w.defender().equals(kingdom)) {
            throw new IllegalStateException("you declared this war, so it's up to them to accept it");
        }
        w.activate();
    }

    /**
     * {@code kingdom} wants peace. A war that was never accepted is over at once; one that's being fought
     * ends when both sides have asked. Returns true if it's over.
     */
    public synchronized boolean offerTruce(UUID warId, UUID kingdom) {
        War w = require(warId);
        UUID other = truces.put(warId, kingdom);
        if (w.state() == WarState.ACTIVE && (other == null || other.equals(kingdom))) {
            return false;
        }
        truces.remove(warId);
        w.end(WarOutcome.TRUCE);
        return true;
    }

    /** Ends every war of a kingdom that isn't among {@code existing}; returns how many. */
    public synchronized int endAllExcept(Collection<UUID> existing) {
        int ended = 0;
        for (War w : byId.values()) {
            if (w.isOngoing() && !(existing.contains(w.attacker()) && existing.contains(w.defender()))) {
                w.end(WarOutcome.TRUCE);
                ended++;
            }
        }
        return ended;
    }

    public synchronized void end(UUID warId, WarOutcome outcome) {
        require(warId).end(outcome);
    }

    /** Reinstate a war from storage in whatever state it was last saved. */
    public synchronized War restore(UUID id, UUID attacker, UUID defender, WarState state, WarOutcome outcome) {
        return restore(id, attacker, defender, state, outcome, 0, 0);
    }

    /** Reinstate a war from storage, including its score. */
    public synchronized War restore(UUID id, UUID attacker, UUID defender, WarState state, WarOutcome outcome,
                                    int attackerScore, int defenderScore) {
        War war = new War(id, attacker, defender);
        war.setScores(attackerScore, defenderScore);
        switch (state) {
            case DECLARED -> { /* already declared */ }
            case ACTIVE -> war.activate();
            case ENDED -> war.end(outcome);
        }
        byId.put(id, war);
        return war;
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
