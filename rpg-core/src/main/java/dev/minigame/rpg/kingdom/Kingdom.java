package dev.minigame.rpg.kingdom;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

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
    // Autosave reads these off the main thread.
    private volatile City capital;
    private volatile int boughtLand;
    private final List<City> towns = new CopyOnWriteArrayList<>();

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

    /** True for a kingdom that was always there rather than founded by a player. */
    public boolean natural() {
        return isNatural(id);
    }

    /** Players' kingdoms have random ids; those of the others are worked out from where they lie. */
    public static boolean isNatural(UUID id) {
        return id.version() == 3;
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

    /** Chunks of claim limit the kingdom has paid for, on top of what it gets for free. */
    public int boughtLand() {
        return boughtLand;
    }

    /** Adds {@code chunks} to the land paid for (also the load path, from 0). */
    public void addBoughtLand(int chunks) {
        if (chunks < 0) {
            throw new IllegalArgumentException("chunks must not be negative: " + chunks);
        }
        boughtLand += chunks;
    }

    /** The kingdom's capital, once one has been built. */
    public Optional<City> capital() {
        return Optional.ofNullable(capital);
    }

    /** Every city, the capital first. */
    public List<City> cities() {
        List<City> all = new ArrayList<>();
        capital().ifPresent(all::add);
        all.addAll(towns);
        return all;
    }

    public Optional<City> city(String name) {
        return cities().stream().filter(c -> c.name().equalsIgnoreCase(name.trim())).findFirst();
    }

    /** How many cities the kingdom may have, capital included: one per level of the capital. */
    public int cityLimit() {
        return capital == null ? 1 : capital.level();
    }

    /** Records the capital; a kingdom only ever has one. */
    public void foundCapital(City founded) {
        Objects.requireNonNull(founded, "founded");
        if (capital != null) {
            throw new IllegalStateException("this kingdom already has a capital");
        }
        capital = founded;
    }

    /** Adds a city besides the capital, if the capital is big enough to support another. */
    public void foundTown(City founded) {
        Objects.requireNonNull(founded, "founded");
        if (capital == null) {
            throw new IllegalStateException("Build your capital first.");
        }
        if (city(founded.name()).isPresent()) {
            throw new IllegalStateException("Your kingdom already has a city with that name.");
        }
        if (cities().size() >= cityLimit()) {
            throw new IllegalStateException(capital.level() >= City.MAX_LEVEL
                    ? "Your kingdom already has the most cities it can have (" + cityLimit() + ")."
                    : "A level " + capital.level() + " capital supports " + cityLimit()
                            + (cityLimit() == 1 ? " city" : " cities") + ". Expand the capital to found another.");
        }
        towns.add(founded);
    }

    /** Puts back a city from storage, without the founding rules. */
    public void restoreTown(City stored) {
        towns.add(Objects.requireNonNull(stored, "stored"));
    }

    /** Notes that part of a city now stands. */
    public void markBuilt(String cityName, int part, int floorY) {
        if (capital != null && capital.name().equalsIgnoreCase(cityName)) {
            capital = capital.with(part, floorY);
            return;
        }
        for (int i = 0; i < towns.size(); i++) {
            if (towns.get(i).name().equalsIgnoreCase(cityName)) {
                towns.set(i, towns.get(i).with(part, floorY));
                return;
            }
        }
    }

    /** Moves the capital up one level. */
    public void expandCapital() {
        if (capital == null) {
            throw new IllegalStateException("this kingdom has no capital yet");
        }
        capital = capital.expanded();
    }

    /** Moves another city up one level; it can't outgrow the capital. */
    public void expandTown(String name) {
        for (int i = 0; i < towns.size(); i++) {
            City town = towns.get(i);
            if (town.name().equalsIgnoreCase(name)) {
                if (town.level() >= capital.level()) {
                    throw new IllegalStateException(town.name() + " can't outgrow the capital.");
                }
                towns.set(i, town.expanded());
                return;
            }
        }
        throw new IllegalStateException("no city called " + name);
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
