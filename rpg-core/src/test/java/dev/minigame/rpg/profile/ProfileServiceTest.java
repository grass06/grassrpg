package dev.minigame.rpg.profile;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.skill.StandardXpCurve;
import dev.minigame.rpg.skill.XpCurve;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProfileServiceTest {

    private final XpCurve curve = new StandardXpCurve();

    @Test
    void loadCreatesAFreshProfileForANewPlayer() {
        ProfileService svc = new ProfileService(new InMemoryProfileRepository());
        UUID id = UUID.randomUUID();
        PlayerProfile p = svc.load(id, "Ada");
        assertEquals(id, p.playerId());
        assertEquals("Ada", p.lastKnownName());
        assertEquals(Money.ZERO, p.purse().balance());
    }

    @Test
    void loadReturnsTheSameCachedInstance() {
        ProfileService svc = new ProfileService(new InMemoryProfileRepository());
        UUID id = UUID.randomUUID();
        PlayerProfile first = svc.load(id, "Ada");
        first.purse().deposit(Money.ofCopper(500));
        PlayerProfile second = svc.load(id, "Ada");
        assertSame(first, second, "a second load while online must not wipe in-session changes");
        assertEquals(Money.ofCopper(500), second.purse().balance());
    }

    @Test
    void unloadPersistsAndEvicts() {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        ProfileService svc = new ProfileService(repo);
        UUID id = UUID.randomUUID();

        PlayerProfile p = svc.load(id, "Ada");
        p.purse().deposit(Money.of(0, 1, 0, 0));
        p.skills().addXp("baking", 120, curve);
        svc.unload(id);

        assertTrue(svc.get(id).isEmpty(), "profile should be evicted from the cache after unload");
        PlayerProfile reloaded = svc.load(id, "Ada");
        assertEquals(Money.of(0, 1, 0, 0), reloaded.purse().balance());
        assertEquals(120L, reloaded.skills().get("baking").totalXp());
    }

    @Test
    void saveAllPersistsWithoutEvicting() {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        ProfileService svc = new ProfileService(repo);
        UUID id = UUID.randomUUID();
        PlayerProfile p = svc.load(id, "Ada");
        p.purse().deposit(Money.ofCopper(42));
        svc.saveAll();

        assertTrue(svc.get(id).isPresent(), "saveAll must not evict");
        assertEquals(Money.ofCopper(42), repo.find(id).orElseThrow().purse().balance());
    }

    @Test
    void someoneWhoIsBackAlreadyKeepsTheirProfile() {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        ProfileService svc = new ProfileService(repo);
        UUID id = UUID.randomUUID();
        PlayerProfile p = svc.load(id, "Ada");
        p.purse().deposit(Money.ofCopper(7));
        svc.unload(id, () -> true);

        assertSame(p, svc.get(id).orElseThrow());
        assertEquals(Money.ofCopper(7), repo.find(id).orElseThrow().purse().balance());
    }
}
