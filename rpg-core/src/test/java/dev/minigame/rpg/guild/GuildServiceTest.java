package dev.minigame.rpg.guild;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.persistence.SqliteWorldStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GuildServiceTest {

    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private final GuildService guilds = new GuildService(new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });
    private final UUID leader = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    private Guild wolves() {
        Guild g = guilds.create("The Wolf Pack", "wolf", leader);
        guilds.invite(leader, friend);
        guilds.accept(friend, g.id());
        return g;
    }

    @Test
    void namesAndTagsAreUniqueAndSafeToShow() {
        wolves();
        assertEquals("WOLF", guilds.guildOf(leader).orElseThrow().tag());
        assertThrows(IllegalStateException.class, () -> guilds.create("the wolf pack", "ABC", other));
        assertThrows(IllegalStateException.class, () -> guilds.create("Others", "Wolf", other));
        assertThrows(IllegalStateException.class, () -> guilds.create("<red>Hi", "ABC", other));
        assertThrows(IllegalStateException.class, () -> guilds.create("Others", "<b>", other));
        assertThrows(IllegalStateException.class, () -> guilds.create("Second", "TWO", leader), "one guild each");
        assertEquals(guilds.byName("wolf"), guilds.byName("The Wolf Pack"));
    }

    @Test
    void peopleJoinOnlyByAnInviteThatRunsOut() {
        Guild g = wolves();
        assertTrue(guilds.together(leader, friend));
        assertFalse(guilds.together(leader, other));
        assertFalse(guilds.together(other, UUID.randomUUID()), "no guild isn't a guild in common");
        assertThrows(IllegalStateException.class, () -> guilds.accept(other, g.id()));
        assertThrows(IllegalStateException.class, () -> guilds.invite(friend, other), "plain members can't invite");
        guilds.invite(leader, other);
        now = now.plus(GuildService.INVITE_LIFETIME).plusSeconds(1);
        assertThrows(IllegalStateException.class, () -> guilds.accept(other, g.id()));
    }

    @Test
    void aFullGuildTakesNobodyUntilItGrows() {
        Guild g = guilds.create("Crowd", "CRWD", leader);
        for (int i = 1; i < g.room(); i++) {
            UUID p = UUID.randomUUID();
            guilds.invite(leader, p);
            guilds.accept(p, g.id());
        }
        assertThrows(IllegalStateException.class, () -> guilds.invite(leader, other));
        assertTrue(g.addXp(1000));
        guilds.invite(leader, other);
        guilds.accept(other, g.id());
        assertEquals(11, g.members().size());
    }

    @Test
    void ranksDecideWhoMayDoWhat() {
        Guild g = wolves();
        guilds.invite(leader, other);
        guilds.accept(other, g.id());
        assertThrows(IllegalStateException.class, () -> guilds.kick(friend, other));
        guilds.setRank(leader, friend, Rank.OFFICER);
        guilds.setRank(leader, other, Rank.OFFICER);
        assertThrows(IllegalStateException.class, () -> guilds.kick(friend, other), "officers can't kick each other");
        assertThrows(IllegalStateException.class, () -> guilds.kick(friend, leader));
        assertThrows(IllegalStateException.class, () -> guilds.leave(leader), "a guild is never left without a leader");
        guilds.setLeader(leader, friend);
        assertEquals(friend, g.leader());
        assertEquals(Rank.OFFICER, g.rankOf(leader).orElseThrow());
        guilds.leave(leader);
        assertTrue(guilds.guildOf(leader).isEmpty());
        assertThrows(IllegalStateException.class, () -> guilds.disband(other));
        guilds.disband(friend);
        assertTrue(guilds.guildOf(other).isEmpty() && guilds.all().isEmpty());
    }

    @Test
    void levelsTakeEverMoreAndEnd() {
        Guild g = wolves();
        assertEquals(1, g.level());
        assertFalse(g.addXp(999));
        assertTrue(g.addXp(1));
        assertEquals(2, g.level());
        assertEquals(3000, g.xpToNext());
        g.addXp(10_000_000);
        assertEquals(Guild.MAX_LEVEL, g.level());
        assertEquals(0, g.xpToNext());
        assertEquals(20, g.bonusPercent());
    }

    @Test
    void guildsSurviveARestart(@TempDir Path dir) {
        Guild g = wolves();
        guilds.setRank(leader, friend, Rank.OFFICER);
        g.addXp(4321);
        g.bank().deposit(Money.ofCopper(777));
        GuildService back = new GuildService();
        try (SqliteWorldStore store = new SqliteWorldStore(dir.resolve("world.db"))) {
            store.saveGuilds(guilds);
            store.saveGuilds(guilds);
        }
        try (SqliteWorldStore store = new SqliteWorldStore(dir.resolve("world.db"))) {
            store.loadGuilds(back);
        }
        Guild b = back.guildOf(friend).orElseThrow();
        assertEquals(g.id(), b.id());
        assertEquals(g.members(), b.members());
        assertEquals(g.foundedAt(), b.foundedAt());
        assertEquals(4321, b.xp());
        assertEquals(Money.ofCopper(777), b.bank().balance());
        assertEquals(leader, b.leader());
        assertEquals("WOLF", b.tag());
    }
}
