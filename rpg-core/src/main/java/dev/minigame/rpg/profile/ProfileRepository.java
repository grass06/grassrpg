package dev.minigame.rpg.profile;

import java.util.Optional;
import java.util.UUID;

/**
 * Where profiles are stored. Everything behind this interface so the storage backend can change
 * (SQLite for local dev, MySQL/Redis for the network) without touching game code. Implementations
 * must be safe to call from asynchronous tasks.
 */
public interface ProfileRepository {

    /** Loads a profile, or empty if this player has never been seen. */
    Optional<PlayerProfile> find(UUID playerId);

    /** Persists a profile, inserting or updating as needed. */
    void save(PlayerProfile profile);

    /** Flushes any buffered writes and releases resources. */
    default void close() {
    }
}
