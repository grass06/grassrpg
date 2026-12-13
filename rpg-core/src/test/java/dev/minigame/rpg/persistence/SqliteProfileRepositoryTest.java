package dev.minigame.rpg.persistence;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.skill.StandardXpCurve;
import dev.minigame.rpg.skill.XpCurve;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteProfileRepositoryTest {

    private final XpCurve curve = new StandardXpCurve();

    @Test
    void savesAndReloadsAProfile(@TempDir Path dir) {
        Path db = dir.resolve("rpg.db");
        UUID id = UUID.randomUUID();

        SqliteProfileRepository repo = new SqliteProfileRepository(db);
        PlayerProfile p = new PlayerProfile(id, "Ada");
        p.purse().deposit(Money.of(1, 2, 3, 4));
        p.skills().addXp("baking", 250, curve);
        p.skills().addXp("mining", 10, curve);
        p.setJobId("baker");
        p.adjustDignity(350);
        repo.save(p);
        repo.close();

        // Reopen from scratch to prove it actually hit disk.
        SqliteProfileRepository reopened = new SqliteProfileRepository(db);
        PlayerProfile loaded = reopened.find(id).orElseThrow();
        assertEquals("Ada", loaded.lastKnownName());
        assertEquals("baker", loaded.jobId());
        assertEquals(Money.of(1, 2, 3, 4), loaded.purse().balance());
        assertEquals(250L, loaded.skills().get("baking").totalXp());
        assertEquals(10L, loaded.skills().get("mining").totalXp());
        assertEquals(350L, loaded.dignity().score());
        assertEquals(dev.minigame.rpg.reputation.DignityTier.HONORED, loaded.dignity().tier());
        reopened.close();
    }

    @Test
    void unknownPlayerIsEmpty(@TempDir Path dir) {
        SqliteProfileRepository repo = new SqliteProfileRepository(dir.resolve("rpg.db"));
        assertTrue(repo.find(UUID.randomUUID()).isEmpty());
        repo.close();
    }

    @Test
    void savingTwiceUpdatesRatherThanDuplicating(@TempDir Path dir) {
        Path db = dir.resolve("rpg.db");
        UUID id = UUID.randomUUID();
        SqliteProfileRepository repo = new SqliteProfileRepository(db);

        PlayerProfile p = new PlayerProfile(id, "Ada");
        p.purse().deposit(Money.ofCopper(100));
        p.skills().addXp("baking", 50, curve);
        repo.save(p);

        p.purse().deposit(Money.ofCopper(25));   // now 125
        p.skills().addXp("baking", 50, curve);    // now 100
        repo.save(p);

        PlayerProfile loaded = repo.find(id).orElseThrow();
        assertEquals(Money.ofCopper(125), loaded.purse().balance());
        assertEquals(100L, loaded.skills().get("baking").totalXp());
        repo.close();
    }
}
