package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.title.TitleService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MembershipTest {

    private static final class TestClock extends Clock {
        Instant now = Instant.EPOCH;

        @Override public Instant instant() {
            return now;
        }

        @Override public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final TestClock clock = new TestClock();
    private final KingdomService kingdoms = new KingdomService(new TitleService(), new ClaimMap(), clock);
    private final Membership membership = new Membership(kingdoms, clock);
    private final UUID founder = UUID.randomUUID();
    private final UUID officer = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final UUID outsider = UUID.randomUUID();
    private final Kingdom avalon = kingdoms.create("Avalon", founder);

    MembershipTest() {
        kingdoms.join(avalon.id(), officer, Rank.OFFICER);
        kingdoms.join(avalon.id(), member, Rank.MEMBER);
    }

    @Test
    void anInvitedPlayerJoinsAsAPlainMember() {
        membership.invite(founder, outsider);
        assertEquals(Set.of(avalon.id()), membership.invitesFor(outsider));
        assertSame(avalon, membership.accept(outsider, avalon.id()));
        assertEquals(Optional.of(Rank.MEMBER), avalon.rankOf(outsider));
        assertTrue(membership.invitesFor(outsider).isEmpty(), "the invite is used up");
    }

    @Test
    void joiningNeedsAnInvite() {
        assertThrows(IllegalStateException.class, () -> membership.accept(outsider, avalon.id()));
        assertFalse(avalon.isMember(outsider));
    }

    @Test
    void invitesExpire() {
        membership.invite(officer, outsider);
        clock.now = clock.now.plus(Membership.INVITE_LIFETIME).plus(Duration.ofSeconds(1));
        assertTrue(membership.invitesFor(outsider).isEmpty());
        assertThrows(IllegalStateException.class, () -> membership.accept(outsider, avalon.id()));
    }

    @Test
    void plainMembersCannotInviteAndPeopleInAKingdomCannotBeInvited() {
        assertThrows(IllegalStateException.class, () -> membership.invite(member, outsider));
        assertThrows(IllegalStateException.class, () -> membership.invite(outsider, UUID.randomUUID()));
        assertThrows(IllegalStateException.class, () -> membership.invite(founder, member));
        kingdoms.create("Camelot", outsider);
        assertThrows(IllegalStateException.class, () -> membership.invite(founder, outsider));
    }

    @Test
    void anInviteDoesNotMoveSomeoneWhoHasSinceFoundedAKingdom() {
        membership.invite(founder, outsider);
        Kingdom own = kingdoms.create("Camelot", outsider);
        assertThrows(IllegalStateException.class, () -> membership.accept(outsider, avalon.id()));
        assertSame(own, kingdoms.kingdomOf(outsider).orElseThrow());
    }

    @Test
    void invitesToADisbandedKingdomAreWorthless() {
        membership.invite(founder, outsider);
        kingdoms.disband(avalon.id());
        assertTrue(membership.invitesFor(outsider).isEmpty());
        assertThrows(IllegalStateException.class, () -> membership.accept(outsider, avalon.id()));
    }

    @Test
    void officersKickMembersButOnlyTheFounderKicksOfficers() {
        UUID officer2 = UUID.randomUUID();
        kingdoms.join(avalon.id(), officer2, Rank.OFFICER);
        assertThrows(IllegalStateException.class, () -> membership.kick(officer, officer2));
        assertThrows(IllegalStateException.class, () -> membership.kick(officer, founder));
        assertThrows(IllegalStateException.class, () -> membership.kick(member, officer));
        assertThrows(IllegalStateException.class, () -> membership.kick(founder, founder));
        assertThrows(IllegalStateException.class, () -> membership.kick(founder, outsider));

        membership.kick(officer, member);
        assertTrue(kingdoms.kingdomOf(member).isEmpty());
        membership.kick(founder, officer2);
        assertFalse(avalon.isMember(officer2));
    }

    @Test
    void onlyTheFounderPromotesAndDemotes() {
        assertThrows(IllegalStateException.class, () -> membership.setRank(officer, member, Rank.OFFICER));
        membership.setRank(founder, member, Rank.OFFICER);
        assertEquals(Optional.of(Rank.OFFICER), avalon.rankOf(member));
        assertThrows(IllegalStateException.class, () -> membership.setRank(founder, member, Rank.OFFICER),
                "already an officer");
        membership.setRank(founder, member, Rank.MEMBER);
        assertEquals(Optional.of(Rank.MEMBER), avalon.rankOf(member));
        assertThrows(IllegalStateException.class, () -> membership.setRank(founder, founder, Rank.MEMBER));
        assertThrows(IllegalStateException.class, () -> membership.setRank(founder, outsider, Rank.OFFICER));
    }
}
