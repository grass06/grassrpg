package dev.minigame.rpg.profile;

import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.quest.Quest;
import dev.minigame.rpg.reputation.Dignity;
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
    private volatile String jobId; // the player's trade; null = none chosen yet
    private volatile String combatJobId; // null = none chosen yet
    private volatile Quest quest; // null = none taken
    private final Purse purse;
    private final SkillSet skills;
    private volatile Dignity dignity;

    /** A brand-new profile with an empty purse, no skills, no job and starting dignity. */
    public PlayerProfile(UUID playerId, String lastKnownName) {
        this(playerId, lastKnownName, Instant.now(), null, new Purse(), new SkillSet(), Dignity.START.score());
    }

    /** Rehydrates an existing profile from storage. */
    public PlayerProfile(UUID playerId, String lastKnownName, Instant createdAt, String jobId,
                         Purse purse, SkillSet skills, long dignity) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.lastKnownName = lastKnownName;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.jobId = jobId;
        this.purse = Objects.requireNonNull(purse, "purse");
        this.skills = Objects.requireNonNull(skills, "skills");
        this.dignity = new Dignity(dignity);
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

    /** The player's current trade (a production job's id), or null if they haven't taken one. */
    public String jobId() {
        return jobId;
    }

    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    /** The player's current combat job id, or null if they haven't taken one. */
    public String combatJobId() {
        return combatJobId;
    }

    public void setCombatJobId(String combatJobId) {
        this.combatJobId = combatJobId;
    }

    /** The quest they're on, or null. */
    public Quest quest() {
        return quest;
    }

    public void setQuest(Quest quest) {
        this.quest = quest;
    }

    public Purse purse() {
        return purse;
    }

    public SkillSet skills() {
        return skills;
    }

    public Dignity dignity() {
        return dignity;
    }

    public void adjustDignity(long delta) {
        this.dignity = this.dignity.adjust(delta);
    }

    public void setDignity(long score) {
        this.dignity = new Dignity(score);
    }
}
