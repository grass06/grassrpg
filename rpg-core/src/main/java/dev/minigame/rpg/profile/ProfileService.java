package dev.minigame.rpg.profile;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps loaded profiles in memory for the length of a session and brokers all access to the
 * {@link ProfileRepository}. The plugin wires Bukkit join/quit/autosave events to {@link #load},
 * {@link #unload} and {@link #saveAll}; this class itself has no Bukkit dependency so it can be
 * unit-tested directly.
 */
public final class ProfileService {

    private final ProfileRepository repository;
    private final ConcurrentHashMap<UUID, PlayerProfile> online = new ConcurrentHashMap<>();

    public ProfileService(ProfileRepository repository) {
        this.repository = repository;
    }

    /**
     * Loads the player's profile into the session cache (creating a fresh one if they're new) and
     * returns it. If already cached, the cached instance is returned and its name refreshed.
     */
    public PlayerProfile load(UUID playerId, String name) {
        PlayerProfile cached = online.get(playerId);
        if (cached != null) {
            cached.setLastKnownName(name);
            return cached;
        }
        PlayerProfile profile = repository.find(playerId)
                .orElseGet(() -> new PlayerProfile(playerId, name));
        profile.setLastKnownName(name);
        online.put(playerId, profile);
        return profile;
    }

    /** The cached profile for an online player, if loaded. */
    public Optional<PlayerProfile> get(UUID playerId) {
        return Optional.ofNullable(online.get(playerId));
    }

    /** Saves and removes a player's profile from the cache (on quit). */
    public void unload(UUID playerId) {
        PlayerProfile profile = online.remove(playerId);
        if (profile != null) {
            repository.save(profile);
        }
    }

    /** Persists every cached profile without unloading (periodic autosave). */
    public void saveAll() {
        for (PlayerProfile profile : online.values()) {
            repository.save(profile);
        }
    }

    public Collection<PlayerProfile> cached() {
        return online.values();
    }
}
