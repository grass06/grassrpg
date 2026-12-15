package dev.minigame.rpg.kingdom;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Who gets into a kingdom, and who decides. Kingdoms are invite-only because members can build on the
 * land and open its chests. Founders and officers invite and kick; only the founder touches officers.
 * Broken rules throw {@link IllegalStateException} with a message fit to show the player.
 *
 * <p>Invites live in memory: they are short-lived, and a restart simply voids them.
 */
public final class Membership {

    public static final Duration INVITE_LIFETIME = Duration.ofMinutes(5);

    private final KingdomService kingdoms;
    private final Clock clock;
    /** Invited player → kingdom → when the invite runs out. */
    private final Map<UUID, Map<UUID, Instant>> invites = new HashMap<>();

    public Membership(KingdomService kingdoms) {
        this(kingdoms, Clock.systemUTC());
    }

    public Membership(KingdomService kingdoms, Clock clock) {
        this.kingdoms = Objects.requireNonNull(kingdoms, "kingdoms");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Invites {@code target} to the inviter's kingdom; inviting again restarts the clock. */
    public synchronized Kingdom invite(UUID inviter, UUID target) {
        Kingdom kingdom = kingdomOf(inviter);
        if (rank(kingdom, inviter) == Rank.MEMBER) {
            throw new IllegalStateException("Only the founder or an officer can invite people.");
        }
        if (kingdom.isMember(target)) {
            throw new IllegalStateException("They're already in your kingdom.");
        }
        if (kingdoms.kingdomOf(target).isPresent()) {
            throw new IllegalStateException("They already belong to another kingdom.");
        }
        invites.computeIfAbsent(target, t -> new HashMap<>())
                .put(kingdom.id(), clock.instant().plus(INVITE_LIFETIME));
        return kingdom;
    }

    /** The kingdoms with an open invite for {@code player}. */
    public synchronized Set<UUID> invitesFor(UUID player) {
        Map<UUID, Instant> open = invites.get(player);
        if (open == null) {
            return Set.of();
        }
        Instant now = clock.instant();
        open.entrySet().removeIf(e -> now.isAfter(e.getValue()) || kingdoms.byId(e.getKey()).isEmpty());
        if (open.isEmpty()) {
            invites.remove(player);
        }
        return Set.copyOf(new HashSet<>(open.keySet()));
    }

    /** Accepts an invite, joining as a plain member. */
    public synchronized Kingdom accept(UUID player, UUID kingdomId) {
        if (kingdoms.kingdomOf(player).isPresent()) {
            throw new IllegalStateException("You're already in a kingdom. Leave it first with /kingdom leave.");
        }
        if (!invitesFor(player).contains(kingdomId)) {
            throw new IllegalStateException("You need an invite from that kingdom's founder or an officer.");
        }
        kingdoms.join(kingdomId, player, Rank.MEMBER);
        invites.remove(player);
        return kingdoms.byId(kingdomId).orElseThrow();
    }

    /** Throws {@code target} out of the actor's kingdom. */
    public synchronized Kingdom kick(UUID actor, UUID target) {
        Kingdom kingdom = kingdomOf(actor);
        Rank mine = rank(kingdom, actor);
        if (mine == Rank.MEMBER) {
            throw new IllegalStateException("Only the founder or an officer can kick people.");
        }
        Rank theirs = rank(kingdom, target);
        if (theirs == Rank.FOUNDER) {
            throw new IllegalStateException("The founder can't be kicked.");
        }
        if (theirs == Rank.OFFICER && mine != Rank.FOUNDER) {
            throw new IllegalStateException("Only the founder can kick an officer.");
        }
        kingdoms.leave(target);
        return kingdom;
    }

    /** Makes {@code target} an officer or a plain member; founder only. */
    public synchronized Kingdom setRank(UUID actor, UUID target, Rank rank) {
        Kingdom kingdom = kingdomOf(actor);
        if (rank(kingdom, actor) != Rank.FOUNDER) {
            throw new IllegalStateException("Only the founder can change ranks.");
        }
        Rank current = rank(kingdom, target);
        if (current == Rank.FOUNDER || rank == Rank.FOUNDER) {
            throw new IllegalStateException("The founder's rank can't change.");
        }
        if (current == rank) {
            throw new IllegalStateException(rank == Rank.OFFICER ? "They're already an officer."
                    : "They're already a plain member.");
        }
        kingdom.addMember(target, rank);
        return kingdom;
    }

    private Kingdom kingdomOf(UUID player) {
        return kingdoms.kingdomOf(player)
                .orElseThrow(() -> new IllegalStateException("You aren't in a kingdom."));
    }

    private static Rank rank(Kingdom kingdom, UUID player) {
        return kingdom.rankOf(player)
                .orElseThrow(() -> new IllegalStateException("They aren't in your kingdom."));
    }
}
