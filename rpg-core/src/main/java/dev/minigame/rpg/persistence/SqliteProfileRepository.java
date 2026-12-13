package dev.minigame.rpg.persistence;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileRepository;
import dev.minigame.rpg.skill.SkillProgress;
import dev.minigame.rpg.skill.SkillSet;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A SQLite-backed profile store for local development. Two tables: {@code profiles} (one row per
 * player, holding the purse balance in copper and metadata) and {@code skills} (one row per
 * player+skill). The repository interface is storage-agnostic, so swapping this for MySQL/Redis on
 * the network changes nothing in game code.
 *
 * <p>A single connection is held and all access is synchronized. SQLite serializes writers anyway,
 * and profile I/O is low-volume, so this is simple and correct; the network backend will pool.
 */
public final class SqliteProfileRepository implements ProfileRepository {

    private final Connection connection;

    public SqliteProfileRepository(Path databaseFile) {
        try {
            // Reference the driver so it registers even after shading.
            Class.forName("org.sqlite.JDBC");
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toString());
            initSchema();
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Could not open the RPG SQLite database at " + databaseFile, e);
        }
    }

    private void initSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS profiles (
                        player_id   TEXT PRIMARY KEY,
                        name        TEXT,
                        created_at  INTEGER NOT NULL,
                        copper      INTEGER NOT NULL,
                        job         TEXT
                    )""");
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS skills (
                        player_id   TEXT NOT NULL,
                        skill_id    TEXT NOT NULL,
                        total_xp    INTEGER NOT NULL,
                        PRIMARY KEY (player_id, skill_id)
                    )""");
        }
    }

    @Override
    public synchronized Optional<PlayerProfile> find(UUID playerId) {
        try {
            String id = playerId.toString();
            String name;
            String job;
            Instant createdAt;
            long copper;
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT name, created_at, copper, job FROM profiles WHERE player_id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    name = rs.getString("name");
                    createdAt = Instant.ofEpochMilli(rs.getLong("created_at"));
                    copper = rs.getLong("copper");
                    job = rs.getString("job");
                }
            }
            Map<String, SkillProgress> skills = new HashMap<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT skill_id, total_xp FROM skills WHERE player_id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        skills.put(rs.getString("skill_id"), new SkillProgress(rs.getLong("total_xp")));
                    }
                }
            }
            return Optional.of(new PlayerProfile(
                    playerId, name, createdAt, job, new Purse(Money.ofCopper(copper)), new SkillSet(skills)));
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load profile " + playerId, e);
        }
    }

    @Override
    public synchronized void save(PlayerProfile profile) {
        try {
            connection.setAutoCommit(false);
            String id = profile.playerId().toString();
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO profiles (player_id, name, created_at, copper, job) VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT(player_id) DO UPDATE SET
                        name = excluded.name, copper = excluded.copper, job = excluded.job""")) {
                ps.setString(1, id);
                ps.setString(2, profile.lastKnownName());
                ps.setLong(3, profile.createdAt().toEpochMilli());
                ps.setLong(4, profile.purse().balance().copper());
                ps.setString(5, profile.jobId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO skills (player_id, skill_id, total_xp) VALUES (?, ?, ?)
                    ON CONFLICT(player_id, skill_id) DO UPDATE SET total_xp = excluded.total_xp""")) {
                for (Map.Entry<String, SkillProgress> e : profile.skills().view().entrySet()) {
                    ps.setString(1, id);
                    ps.setString(2, e.getKey());
                    ps.setLong(3, e.getValue().totalXp());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw new IllegalStateException("Failed to save profile " + profile.playerId(), e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // nothing useful to do
            }
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // nothing useful to do
        }
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // closing on shutdown; nothing to do
        }
    }
}
