package dev.minigame.rpg.profile;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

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
    public synchronized PlayerProfile load(UUID playerId, String name) {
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
        unload(playerId, () -> false);
    }

    /**
     * The same, unless the player turns out to be {@code back} already: then it is saved and kept. Loading
     * waits until the save is done, so someone who rejoins at once never gets their old progress back.
     */
    public synchronized void unload(UUID playerId, BooleanSupplier back) {
        PlayerProfile profile = online.get(playerId);
        if (profile == null) {
            return;
        }
        repository.save(profile); // if this fails the profile stays, and the next autosave tries again
        if (!back.getAsBoolean()) {
            online.remove(playerId);
        }
    }

    /** Persists every cached profile without unloading (periodic autosave). */
    public synchronized void saveAll() {
        RuntimeException failure = null;
        for (PlayerProfile profile : online.values()) {
            try {
                repository.save(profile);
            } catch (RuntimeException e) {
                failure = e; // the others still have to be saved
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public Collection<PlayerProfile> cached() {
        return online.values();
    }
}
