package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.minigame.rpg.title.TitleService;
import dev.minigame.rpg.title.Titles;

/**
 * Owns the set of kingdoms and the rules that span them: kingdom names are unique (case-insensitive),
 * a player belongs to at most one kingdom, and the founder of the very first kingdom ever created is
 * awarded the one-of-a-kind "First King" title.
 *
 * <p>The service is storage-agnostic and Bukkit-free (it keeps kingdoms in memory); persistence and
 * commands wrap it. A {@link Clock} is injected so founding times are testable.
 */
public final class KingdomService {

    /**
     * Allowed kingdom names. Names are shown in rich chat messages, so anything that could open a
     * formatting tag ({@code <}, {@code &}, {@code :}) is excluded.
     */
    private static final java.util.regex.Pattern VALID_NAME =
            java.util.regex.Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} '_-]{2,23}");

    /** True if {@code name} is safe and sensible for a kingdom or city. */
    public static boolean isValidName(String name) {
        return VALID_NAME.matcher(name).matches();
    }

    private final Map<UUID, Kingdom> byId = new ConcurrentHashMap<>();
    private final Map<String, UUID> byName = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> playerKingdom = new ConcurrentHashMap<>();
    private final TitleService titles;
    private final ClaimMap claims;
    private final Clock clock;

    public KingdomService(TitleService titles, ClaimMap claims) {
        this(titles, claims, Clock.systemUTC());
    }

    public KingdomService(TitleService titles, ClaimMap claims, Clock clock) {
        this.titles = Objects.requireNonNull(titles, "titles");
        this.claims = Objects.requireNonNull(claims, "claims");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Found a new kingdom. Fails if the name is blank or already taken (ignoring case), or if the
     * founder already belongs to a kingdom. The founder of the first kingdom ever created is granted
     * the "First King" title.
     */
    public synchronized Kingdom create(String name, UUID founder) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(founder, "founder");
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("a kingdom name must not be blank");
        }
        if (!isValidName(trimmed)) {
            throw new IllegalArgumentException("a kingdom name must be 3-24 letters, digits, spaces, ' - or _, "
                    + "starting with a letter or digit");
        }
        String key = trimmed.toLowerCase();
        if (byName.containsKey(key)) {
            throw new IllegalArgumentException("a kingdom named '" + trimmed + "' already exists");
        }
        if (playerKingdom.containsKey(founder)) {
            throw new IllegalStateException("that player already belongs to a kingdom");
        }
        boolean first = byId.values().stream().allMatch(Kingdom::natural);
        Kingdom kingdom = new Kingdom(UUID.randomUUID(), trimmed, founder, clock.instant());
        byId.put(kingdom.id(), kingdom);
        byName.put(key, kingdom.id());
        playerKingdom.put(founder, kingdom.id());
        if (first) {
            titles.award(founder, Titles.FIRST_KING);
        }
        return kingdom;
    }

    /** Add a player to a kingdom at the given rank; fails if they are already in one. */
    public synchronized void join(UUID kingdomId, UUID player, Rank rank) {
        Kingdom kingdom = require(kingdomId);
        if (playerKingdom.containsKey(player)) {
            throw new IllegalStateException("that player already belongs to a kingdom");
        }
        kingdom.addMember(player, rank);
        playerKingdom.put(player, kingdomId);
    }

    /** Remove a (non-founder) player from their kingdom. */
    public synchronized void leave(UUID player) {
        UUID kingdomId = playerKingdom.get(player);
        if (kingdomId == null) {
            return;
        }
        Kingdom kingdom = byId.get(kingdomId);
        if (kingdom != null) {
            kingdom.removeMember(player);
        }
        playerKingdom.remove(player);
    }

    /** Disband a kingdom: free its name, its members and its claimed land. */
    public synchronized void disband(UUID kingdomId) {
        Kingdom kingdom = byId.remove(kingdomId);
        if (kingdom == null) {
            return;
        }
        byName.remove(kingdom.name().toLowerCase());
        for (UUID member : kingdom.members().keySet()) {
            playerKingdom.remove(member, kingdomId);
        }
        claims.releaseAll(kingdomId);
    }

    /**
     * Reinstate a kingdom from storage, members and treasury intact, without running the
     * create-time rules (unique-name check, First-King award) — the stored state is authoritative.
     */
    public synchronized Kingdom restore(UUID id, String name, UUID founder, Instant foundedAt,
                                        Map<UUID, Rank> members, long treasuryCopper) {
        Kingdom kingdom = new Kingdom(id, name, founder, foundedAt);
        members.forEach((player, rank) -> {
            if (!player.equals(founder)) {
                kingdom.addMember(player, rank);
            }
        });
        if (treasuryCopper > 0) {
            kingdom.treasury().deposit(Money.ofCopper(treasuryCopper));
        }
        byId.put(id, kingdom);
        byName.put(name.toLowerCase(), id);
        for (UUID member : kingdom.members().keySet()) {
            playerKingdom.put(member, id);
        }
        return kingdom;
    }

    public Optional<Kingdom> byId(UUID kingdomId) {
        return Optional.ofNullable(byId.get(kingdomId));
    }

    public Optional<Kingdom> byName(String name) {
        UUID id = byName.get(name.trim().toLowerCase());
        return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id));
    }

    public Optional<Kingdom> kingdomOf(UUID player) {
        UUID id = playerKingdom.get(player);
        return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id));
    }

    public Collection<Kingdom> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int count() {
        return byId.size();
    }

    private Kingdom require(UUID kingdomId) {
        Kingdom kingdom = byId.get(kingdomId);
        if (kingdom == null) {
            throw new IllegalArgumentException("no such kingdom: " + kingdomId);
        }
        return kingdom;
    }
}
