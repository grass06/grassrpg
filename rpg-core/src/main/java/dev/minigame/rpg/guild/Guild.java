package dev.minigame.rpg.guild;

import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.kingdom.Rank;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A band of adventurers. A guild has no land and fights no wars; its members may come from any kingdom
 * or none. They share a bank, a chat and a level, which rises with what they all learn and gives each
 * of them more experience from monsters and the guild more room. The rules about who may do what are in
 * {@link GuildService}.
 */
public final class Guild {

    public static final int MAX_LEVEL = 10;
    private static final long XP_STEP = 1000;

    private final UUID id;
    private final String name;
    private final String tag;
    private final Instant foundedAt;
    private final Map<UUID, Rank> members = new ConcurrentHashMap<>();
    private final Purse bank = new Purse();
    private volatile UUID leader;
    private volatile long xp;

    Guild(UUID id, String name, String tag, UUID leader, Instant foundedAt, long xp) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.tag = Objects.requireNonNull(tag, "tag");
        this.leader = Objects.requireNonNull(leader, "leader");
        this.foundedAt = Objects.requireNonNull(foundedAt, "foundedAt");
        this.xp = Math.max(0, xp);
        members.put(leader, Rank.FOUNDER);
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    /** The few letters shown in front of its members' names. */
    public String tag() {
        return tag;
    }

    public UUID leader() {
        return leader;
    }

    public Instant foundedAt() {
        return foundedAt;
    }

    public Purse bank() {
        return bank;
    }

    /** Everyone in the guild; the leader's rank is {@link Rank#FOUNDER}. */
    public Map<UUID, Rank> members() {
        return Map.copyOf(members);
    }

    public Optional<Rank> rankOf(UUID player) {
        return Optional.ofNullable(members.get(player));
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    void setMember(UUID player, Rank rank) {
        members.put(player, rank);
    }

    void removeMember(UUID player) {
        members.remove(player);
    }

    void setLeader(UUID player) {
        members.put(leader, Rank.OFFICER);
        members.put(player, Rank.FOUNDER);
        leader = player;
    }

    public long xp() {
        return xp;
    }

    /** Adds experience; returns true if that raised the guild's level. */
    public synchronized boolean addXp(long amount) {
        int before = level();
        xp += Math.max(0, amount);
        return level() > before;
    }

    /** All the experience it takes to reach a level. */
    static long xpFor(int level) {
        return XP_STEP * (level - 1) * (level - 1);
    }

    public int level() {
        int level = 1;
        while (level < MAX_LEVEL && xp >= xpFor(level + 1)) {
            level++;
        }
        return level;
    }

    /** Experience still missing for the next level, or 0 at the last one. */
    public long xpToNext() {
        int level = level();
        return level >= MAX_LEVEL ? 0 : xpFor(level + 1) - xp;
    }

    public int room() {
        return 8 + 2 * level();
    }

    /** How much more experience members get from monsters, in percent. */
    public int bonusPercent() {
        return 2 * level();
    }
}
