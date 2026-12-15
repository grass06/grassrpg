package dev.minigame.rpg.kingdom;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.minigame.rpg.economy.Purse;

/**
 * A player-founded kingdom: a named group with a founder, ranked members and a shared treasury.
 * Membership is kept as a map from player id to {@link Rank}; the founder is always a member with
 * {@link Rank#FOUNDER}. The treasury is an ordinary {@link Purse} so kingdom funds behave exactly
 * like a player's coins.
 *
 * <p>This type models a single kingdom in isolation; cross-kingdom rules (unique names, one kingdom
 * per player, awarding "First King") live in {@link KingdomService}.
 */
public final class Kingdom {

    private final UUID id;
    private final String name;
    private final UUID founder;
    private final Instant foundedAt;
    private final Map<UUID, Rank> members = new ConcurrentHashMap<>();
    private final Purse treasury = new Purse();
    private volatile Capital capital; // volatile: autosave reads it off the main thread

    public Kingdom(UUID id, String name, UUID founder, Instant foundedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.founder = Objects.requireNonNull(founder, "founder");
        this.foundedAt = Objects.requireNonNull(foundedAt, "foundedAt");
        members.put(founder, Rank.FOUNDER);
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public UUID founder() {
        return founder;
    }

    public Instant foundedAt() {
        return foundedAt;
    }

    public Purse treasury() {
        return treasury;
    }

    /** The kingdom's capital, once one has been built. */
    public Optional<Capital> capital() {
        return Optional.ofNullable(capital);
    }

    /** Records the capital; a kingdom only ever has one. */
    public void foundCapital(Capital founded) {
        Objects.requireNonNull(founded, "founded");
        if (capital != null) {
            throw new IllegalStateException("this kingdom already has a capital");
        }
        capital = founded;
    }

    /** Moves the capital up one level. */
    public void expandCapital() {
        if (capital == null) {
            throw new IllegalStateException("this kingdom has no capital yet");
        }
        capital = capital.expanded();
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    public Optional<Rank> rankOf(UUID player) {
        return Optional.ofNullable(members.get(player));
    }

    public int memberCount() {
        return members.size();
    }

    public Map<UUID, Rank> members() {
        return Collections.unmodifiableMap(new HashMap<>(members));
    }

    /**
     * Add a member at the given rank. The founder rank cannot be handed out this way (there is
     * exactly one founder, set at construction); adding an existing member updates their rank unless
     * that would create a second founder.
     */
    void addMember(UUID player, Rank rank) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(rank, "rank");
        if (rank == Rank.FOUNDER) {
            throw new IllegalArgumentException("a kingdom has exactly one founder; cannot add another");
        }
        members.put(player, rank);
    }

    /** Remove a member. The founder cannot be removed (disband the kingdom instead). */
    void removeMember(UUID player) {
        if (founder.equals(player)) {
            throw new IllegalStateException("the founder cannot leave; disband the kingdom instead");
        }
        members.remove(player);
    }
}
