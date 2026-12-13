package dev.minigame.rpg.kingdom;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A war between two kingdoms, the attacker (the one that declared it) and the defender. It walks a
 * strict state machine: {@link WarState#DECLARED} -> {@link WarState#ACTIVE} -> {@link WarState#ENDED}.
 * Each transition is guarded, so a war can never skip a stage or run backwards, and once ended it
 * carries the {@link WarOutcome}. Transitions are driven through {@link WarService}.
 */
public final class War {

    private final UUID id;
    private final UUID attacker;
    private final UUID defender;
    private WarState state = WarState.DECLARED;
    private WarOutcome outcome;

    public War(UUID id, UUID attacker, UUID defender) {
        this.id = Objects.requireNonNull(id, "id");
        this.attacker = Objects.requireNonNull(attacker, "attacker");
        this.defender = Objects.requireNonNull(defender, "defender");
        if (attacker.equals(defender)) {
            throw new IllegalArgumentException("a kingdom cannot go to war with itself");
        }
    }

    public UUID id() {
        return id;
    }

    public UUID attacker() {
        return attacker;
    }

    public UUID defender() {
        return defender;
    }

    public WarState state() {
        return state;
    }

    public Optional<WarOutcome> outcome() {
        return Optional.ofNullable(outcome);
    }

    /** Whether this war involves the given kingdom on either side. */
    public boolean involves(UUID kingdomId) {
        return attacker.equals(kingdomId) || defender.equals(kingdomId);
    }

    /** Whether this war is not yet finished (declared or active). */
    public boolean isOngoing() {
        return state != WarState.ENDED;
    }

    void activate() {
        if (state != WarState.DECLARED) {
            throw new IllegalStateException("only a declared war can be activated (was " + state + ")");
        }
        state = WarState.ACTIVE;
    }

    void end(WarOutcome result) {
        Objects.requireNonNull(result, "result");
        if (state == WarState.ENDED) {
            throw new IllegalStateException("this war has already ended");
        }
        state = WarState.ENDED;
        outcome = result;
    }
}
