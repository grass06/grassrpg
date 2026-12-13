package dev.minigame.rpg.profile;

import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.skill.SkillSet;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Everything the RPG remembers about one player: their purse, their skills, and a little metadata.
 * This is the aggregate that persistence loads and saves as a unit. It is deliberately a plain
 * mutable holder — the interesting rules live in {@link Purse} and {@link SkillSet}.
 */
public final class PlayerProfile {

    private final UUID playerId;
    private final Instant createdAt;
    private volatile String lastKnownName;
    private final Purse purse;
    private final SkillSet skills;

    /** A brand-new profile with an empty purse and no skills. */
    public PlayerProfile(UUID playerId, String lastKnownName) {
        this(playerId, lastKnownName, Instant.now(), new Purse(), new SkillSet());
    }

    /** Rehydrates an existing profile from storage. */
    public PlayerProfile(UUID playerId, String lastKnownName, Instant createdAt, Purse purse, SkillSet skills) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.lastKnownName = lastKnownName;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.purse = Objects.requireNonNull(purse, "purse");
        this.skills = Objects.requireNonNull(skills, "skills");
    }

    public UUID playerId() {
        return playerId;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String lastKnownName() {
        return lastKnownName;
    }

    public void setLastKnownName(String name) {
        this.lastKnownName = name;
    }

    public Purse purse() {
        return purse;
    }

    public SkillSet skills() {
        return skills;
    }
}
