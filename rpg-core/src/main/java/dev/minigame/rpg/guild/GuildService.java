package dev.minigame.rpg.guild;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Rank;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Every guild and the rules about them: names and tags are unique, a player is in one guild at most,
 * people join by invitation, officers invite and kick, and only the leader touches officers. Broken
 * rules throw {@link IllegalStateException} with a message fit to show the player.
 */
public final class GuildService {

    /** What it costs to found a guild. */
    public static final Money COST = Money.of(0, 0, 5, 0);
    public static final Duration INVITE_LIFETIME = Duration.ofMinutes(5);
    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9]{2,5}");

    private final Map<UUID, Guild> guilds = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> guildOf = new ConcurrentHashMap<>();
    /** Invited player → guild → when the invite runs out. */
    private final Map<UUID, Map<UUID, Instant>> invites = new HashMap<>();
    private final Clock clock;

    public GuildService() {
        this(Clock.systemUTC());
    }

    GuildService(Clock clock) {
        this.clock = clock;
    }

    /** Says what's wrong with founding such a guild, if anything, so nobody pays for one they can't have. */
    public synchronized void check(String name, String tag, UUID leader) {
        if (guildOf.containsKey(leader)) {
            throw new IllegalStateException("You're already in a guild.");
        }
        if (!KingdomService.isValidName(name)) {
            throw new IllegalStateException("A guild name must be 3-24 letters, digits, spaces, ' - or _, starting with a letter or digit.");
        }
        if (!TAG.matcher(tag).matches()) {
            throw new IllegalStateException("A tag must be 2-5 letters or digits.");
        }
        if (byName(name).isPresent()) {
            throw new IllegalStateException("There's already a guild with that name.");
        }
        if (guilds.values().stream().anyMatch(g -> g.tag().equalsIgnoreCase(tag))) {
            throw new IllegalStateException("Another guild already uses that tag.");
        }
    }

    public synchronized Guild create(String name, String tag, UUID leader) {
        check(name, tag, leader);
        return add(new Guild(UUID.randomUUID(), name, tag.toUpperCase(Locale.ROOT), leader, clock.instant(), 0));
    }

    private Guild add(Guild g) {
        guilds.put(g.id(), g);
        g.members().keySet().forEach(m -> guildOf.put(m, g.id()));
        return g;
    }

    /** Puts a guild back from storage. */
    public synchronized void restore(UUID id, String name, String tag, UUID leader, Instant foundedAt, long xp, long copper,
                                     Map<UUID, Rank> members) {
        Guild g = new Guild(id, name, tag, leader, foundedAt, xp);
        members.forEach((player, rank) -> {
            if (!player.equals(leader)) {
                g.setMember(player, rank == Rank.FOUNDER ? Rank.OFFICER : rank);
            }
        });
        if (copper > 0) {
            g.bank().deposit(Money.ofCopper(copper));
        }
        add(g);
    }

    public Collection<Guild> all() {
        return List.copyOf(guilds.values());
    }

    public Optional<Guild> byId(UUID id) {
        return Optional.ofNullable(guilds.get(id));
    }

    /** Finds a guild by its name or its tag. */
    public Optional<Guild> byName(String nameOrTag) {
        String n = nameOrTag.trim();
        return guilds.values().stream().filter(g -> g.name().equalsIgnoreCase(n)).findFirst()
                .or(() -> guilds.values().stream().filter(g -> g.tag().equalsIgnoreCase(n)).findFirst());
    }

    public Optional<Guild> guildOf(UUID player) {
        return Optional.ofNullable(guildOf.get(player)).map(guilds::get);
    }

    public boolean together(UUID a, UUID b) {
        UUID guild = guildOf.get(a);
        return guild != null && guild.equals(guildOf.get(b));
    }

    /** Invites someone; inviting again restarts the clock. */
    public synchronized Guild invite(UUID inviter, UUID target) {
        Guild g = managed(inviter);
        if (g.isMember(target)) {
            throw new IllegalStateException("They're already in your guild.");
        }
        if (guildOf.containsKey(target)) {
            throw new IllegalStateException("They're already in another guild.");
        }
        requireRoom(g);
        invites.computeIfAbsent(target, t -> new HashMap<>()).put(g.id(), clock.instant().plus(INVITE_LIFETIME));
        return g;
    }

    private static void requireRoom(Guild g) {
        if (g.members().size() >= g.room()) {
            throw new IllegalStateException("The guild is full (" + g.room() + " members). It gets more room as it levels up.");
        }
    }

    /** The guilds with an open invite for this player. */
    public synchronized Set<UUID> invitesFor(UUID player) {
        Map<UUID, Instant> open = invites.get(player);
        if (open == null) {
            return Set.of();
        }
        Instant now = clock.instant();
        open.entrySet().removeIf(e -> now.isAfter(e.getValue()) || !guilds.containsKey(e.getKey()));
        return Set.copyOf(open.keySet());
    }

    public synchronized Guild accept(UUID player, UUID guildId) {
        if (guildOf.containsKey(player)) {
            throw new IllegalStateException("You're already in a guild. Leave it first with /guild leave.");
        }
        if (!invitesFor(player).contains(guildId)) {
            throw new IllegalStateException("You need an invite from that guild's leader or an officer.");
        }
        Guild g = guilds.get(guildId);
        requireRoom(g);
        g.setMember(player, Rank.MEMBER);
        guildOf.put(player, guildId);
        invites.remove(player);
        return g;
    }

    public synchronized Guild leave(UUID player) {
        Guild g = require(player);
        if (g.leader().equals(player)) {
            throw new IllegalStateException("You lead this guild. Hand it over with /guild leader <player>, or end it with /guild disband.");
        }
        g.removeMember(player);
        guildOf.remove(player);
        return g;
    }

    public synchronized Guild kick(UUID actor, UUID target) {
        Guild g = managed(actor);
        Rank theirs = rank(g, target);
        if (theirs == Rank.FOUNDER) {
            throw new IllegalStateException("The leader can't be kicked.");
        }
        if (theirs == Rank.OFFICER && !g.leader().equals(actor)) {
            throw new IllegalStateException("Only the leader can kick an officer.");
        }
        g.removeMember(target);
        guildOf.remove(target);
        return g;
    }

    /** Makes someone an officer or a plain member. */
    public synchronized Guild setRank(UUID actor, UUID target, Rank rank) {
        Guild g = led(actor);
        Rank now = rank(g, target);
        if (now == Rank.FOUNDER) {
            throw new IllegalStateException("You're the leader. Hand the guild over with /guild leader <player>.");
        }
        if (now == rank) {
            throw new IllegalStateException(rank == Rank.OFFICER ? "They're already an officer." : "They're already a plain member.");
        }
        g.setMember(target, rank);
        return g;
    }

    /** Hands the guild over; the old leader stays on as an officer. */
    public synchronized Guild setLeader(UUID actor, UUID target) {
        Guild g = led(actor);
        if (rank(g, target) == Rank.FOUNDER) {
            throw new IllegalStateException("You already lead this guild.");
        }
        g.setLeader(target);
        return g;
    }

    /** Ends the guild; whatever is in its bank is left for the caller to hand out. */
    public synchronized Guild disband(UUID actor) {
        Guild g = led(actor);
        guilds.remove(g.id());
        g.members().keySet().forEach(guildOf::remove);
        return g;
    }

    /** The player's guild if they lead it or are an officer. */
    public Guild managed(UUID player) {
        Guild g = require(player);
        if (rank(g, player) == Rank.MEMBER) {
            throw new IllegalStateException("Only the guild's leader or an officer can do that.");
        }
        return g;
    }

    private Guild led(UUID player) {
        Guild g = require(player);
        if (!g.leader().equals(player)) {
            throw new IllegalStateException("Only the guild's leader can do that.");
        }
        return g;
    }

    public Guild require(UUID player) {
        return guildOf(player).orElseThrow(() -> new IllegalStateException("You aren't in a guild."));
    }

    private static Rank rank(Guild g, UUID player) {
        return g.rankOf(player).orElseThrow(() -> new IllegalStateException("They aren't in your guild."));
    }
}
