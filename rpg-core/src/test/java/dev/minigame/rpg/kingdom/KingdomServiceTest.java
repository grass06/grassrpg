package dev.minigame.rpg.kingdom;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.title.TitleService;

import static org.junit.jupiter.api.Assertions.*;

class KingdomServiceTest {

    private KingdomService service(TitleService titles) {
        return new KingdomService(titles, new ClaimMap(), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    @Test
    void foundingAKingdomMakesTheFounderItsFounderMember() {
        KingdomService svc = service(new TitleService());
        UUID founder = UUID.randomUUID();
        Kingdom k = svc.create("Avalon", founder);

        assertEquals("Avalon", k.name());
        assertEquals(founder, k.founder());
        assertEquals(Rank.FOUNDER, k.rankOf(founder).orElseThrow());
        assertEquals(1, k.memberCount());
        assertEquals(Money.ZERO, k.treasury().balance());
        assertSame(k, svc.kingdomOf(founder).orElseThrow());
    }

    @Test
    void kingdomNamesAreUniqueIgnoringCase() {
        KingdomService svc = service(new TitleService());
        svc.create("Avalon", UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> svc.create("avalon", UUID.randomUUID()));
    }

    @Test
    void blankNamesAreRejected() {
        KingdomService svc = service(new TitleService());
        assertThrows(IllegalArgumentException.class, () -> svc.create("   ", UUID.randomUUID()));
    }

    @Test
    void aPlayerCanFoundOnlyOneKingdom() {
        KingdomService svc = service(new TitleService());
        UUID founder = UUID.randomUUID();
        svc.create("Avalon", founder);
        assertThrows(IllegalStateException.class, () -> svc.create("Camelot", founder));
    }

    @Test
    void onlyTheFirstKingdomsFounderBecomesFirstKing() {
        TitleService titles = new TitleService();
        KingdomService svc = service(titles);
        UUID firstFounder = UUID.randomUUID();
        UUID secondFounder = UUID.randomUUID();

        svc.create("Avalon", firstFounder);
        svc.create("Camelot", secondFounder);

        assertTrue(titles.has(firstFounder, "first_king"));
        assertFalse(titles.has(secondFounder, "first_king"));
    }

    @Test
    void joiningAddsAMemberAndBlocksDoubleMembership() {
        KingdomService svc = service(new TitleService());
        UUID founder = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        Kingdom k = svc.create("Avalon", founder);

        svc.join(k.id(), member, Rank.MEMBER);
        assertEquals(2, k.memberCount());
        assertSame(k, svc.kingdomOf(member).orElseThrow());
        assertThrows(IllegalStateException.class, () -> svc.join(k.id(), member, Rank.OFFICER));
    }

    @Test
    void aMemberCanLeaveButTheFounderCannot() {
        KingdomService svc = service(new TitleService());
        UUID founder = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        Kingdom k = svc.create("Avalon", founder);
        svc.join(k.id(), member, Rank.MEMBER);

        svc.leave(member);
        assertFalse(k.isMember(member));
        assertTrue(svc.kingdomOf(member).isEmpty());
        assertThrows(IllegalStateException.class, () -> svc.leave(founder));
    }

    @Test
    void disbandingFreesTheNameMembersAndClaims() {
        TitleService titles = new TitleService();
        ClaimMap claims = new ClaimMap();
        KingdomService svc = new KingdomService(titles, claims, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        UUID founder = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        Kingdom k = svc.create("Avalon", founder);
        svc.join(k.id(), member, Rank.MEMBER);
        claims.claim(new ChunkPos("world", 0, 0), k.id());

        svc.disband(k.id());

        assertTrue(svc.byId(k.id()).isEmpty());
        assertTrue(svc.kingdomOf(founder).isEmpty());
        assertTrue(svc.kingdomOf(member).isEmpty());
        assertEquals(0, claims.count(k.id()));
        assertDoesNotThrow(() -> svc.create("Avalon", UUID.randomUUID()), "name freed");
    }

    @Test
    void lookupByNameIgnoresCaseAndWhitespace() {
        KingdomService svc = service(new TitleService());
        Kingdom k = svc.create("Avalon", UUID.randomUUID());
        assertSame(k, svc.byName("  AVALON ").orElseThrow());
    }

    @Test
    void kingdomNamesCannotCarryChatFormattingOrCommands() {
        KingdomService ks = new KingdomService(new dev.minigame.rpg.title.TitleService(), new ClaimMap());
        for (String bad : new String[] {"<red>Evil", "<click:run_command:/op me>Hi", "a", "x".repeat(25),
                "Bad&Name", "  ", "-Dash"}) {
            assertThrows(IllegalArgumentException.class, () -> ks.create(bad, java.util.UUID.randomUUID()), bad);
        }
        assertEquals("Avalon of the North", ks.create("Avalon of the North", java.util.UUID.randomUUID()).name());
        assertEquals("King's-Rest_2", ks.create("King's-Rest_2", java.util.UUID.randomUUID()).name());
    }
}
