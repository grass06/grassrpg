package dev.minigame.rpg.persistence;

import dev.minigame.rpg.monster.Lairs;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.quest.Quest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CombatPersistenceTest {

    @TempDir
    Path dir;

    @Test
    void remembersTheCombatJobAndQuestBesideTheTrade() {
        UUID id = UUID.randomUUID();
        Quest quest = new Quest(Quest.Type.HUNT, "zombie", 5, 2, 1, 10, 20, "Hob");
        SqliteProfileRepository repo = new SqliteProfileRepository(dir.resolve("a.db"));
        PlayerProfile p = new PlayerProfile(id, "Ada");
        p.setJobId("baker");
        p.setCombatJobId("mage");
        p.setQuest(quest);
        repo.save(p);
        repo.close();
        repo = new SqliteProfileRepository(dir.resolve("a.db"));
        PlayerProfile back = repo.find(id).orElseThrow();
        assertEquals("baker", back.jobId());
        assertEquals("mage", back.combatJobId());
        assertEquals(quest, back.quest());
        back.setCombatJobId(null);
        back.setQuest(null);
        repo.save(back);
        assertNull(repo.find(id).orElseThrow().combatJobId());
        assertNull(repo.find(id).orElseThrow().quest());
        repo.close();
    }

    @Test
    void opensADatabaseFromBeforeCombatJobs() throws Exception {
        Path db = dir.resolve("old.db");
        UUID id = UUID.randomUUID();
        try (var c = DriverManager.getConnection("jdbc:sqlite:" + db); var st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE profiles (player_id TEXT PRIMARY KEY, name TEXT, created_at INTEGER NOT NULL, copper INTEGER NOT NULL, job TEXT, dignity INTEGER NOT NULL DEFAULT 0)");
            st.executeUpdate("INSERT INTO profiles VALUES ('" + id + "', 'Ada', 5, 120, 'cook', 3)");
        }
        SqliteProfileRepository repo = new SqliteProfileRepository(db);
        PlayerProfile p = repo.find(id).orElseThrow();
        assertEquals("cook", p.jobId());
        assertNull(p.combatJobId());
        assertEquals(120, p.purse().balance().copper());
        repo.close();
    }

    @Test
    void remembersLairs() {
        Path db = dir.resolve("world.db");
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            assertTrue(store.loadLairs().isEmpty());
            store.saveLairs(List.of(new Lairs.Saved("world", -2, 3, 1, new int[] {-500, 70, 1000}, new int[] {-497, 71, 1003}, 42L),
                    new Lairs.Saved("world", 4, 4, 8, null, null, 0)));
        }
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            List<Lairs.Saved> back = store.loadLairs();
            assertEquals(2, back.size());
            Lairs.Saved built = back.stream().filter(l -> l.centre() != null).findFirst().orElseThrow();
            assertArrayEquals(new int[] {-500, 70, 1000}, built.centre());
            assertEquals(42, built.clearedAt());
            assertEquals(-2, built.squareX());
        }
    }
}
