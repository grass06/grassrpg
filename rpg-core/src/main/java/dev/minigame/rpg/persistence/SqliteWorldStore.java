package dev.minigame.rpg.persistence;

import dev.minigame.rpg.guild.Guild;
import dev.minigame.rpg.guild.GuildService;
import dev.minigame.rpg.monster.Lairs;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.reputation.ReputationService;
import dev.minigame.rpg.title.TitleService;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * SQLite persistence for the world-level RPG state that isn't tied to a single player profile:
 * kingdoms and their members, land claims, titles, wars and faction reputation. These datasets are
 * small, so saving rewrites them wholesale inside one transaction — simple and always consistent.
 * On load, the stored state is replayed into the services through their {@code restore} hooks.
 *
 * <p>Like {@link SqliteProfileRepository}, a single connection is held and access is synchronized.
 */
public final class SqliteWorldStore implements AutoCloseable {

    private final Connection connection;

    public SqliteWorldStore(Path databaseFile) {
        try {
            Class.forName("org.sqlite.JDBC");
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toString());
            initSchema();
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Could not open the RPG world database at " + databaseFile, e);
        }
    }

    private void initSchema() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS kingdoms (id TEXT PRIMARY KEY, name TEXT NOT NULL, "
                    + "founder TEXT NOT NULL, founded_at INTEGER NOT NULL, treasury INTEGER NOT NULL DEFAULT 0)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS kingdom_members (kingdom_id TEXT NOT NULL, "
                    + "player_id TEXT NOT NULL, rank TEXT NOT NULL, PRIMARY KEY (kingdom_id, player_id))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS towns (kingdom_id TEXT NOT NULL, name TEXT NOT NULL, "
                    + "world TEXT NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL, "
                    + "level INTEGER NOT NULL, PRIMARY KEY (kingdom_id, name))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS claims (world TEXT NOT NULL, cx INTEGER NOT NULL, "
                    + "cz INTEGER NOT NULL, kingdom_id TEXT NOT NULL, PRIMARY KEY (world, cx, cz))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS titles (player_id TEXT NOT NULL, title_id TEXT NOT NULL, "
                    + "PRIMARY KEY (player_id, title_id))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS wars (id TEXT PRIMARY KEY, attacker TEXT NOT NULL, "
                    + "defender TEXT NOT NULL, state TEXT NOT NULL, outcome TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS reputation (player_id TEXT NOT NULL, "
                    + "faction_id TEXT NOT NULL, score INTEGER NOT NULL, PRIMARY KEY (player_id, faction_id))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS market_goods (good_id TEXT PRIMARY KEY, "
                    + "multiplier REAL NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS market_meta (k TEXT PRIMARY KEY, v REAL NOT NULL)");
            ensureColumn(st, "kingdoms", "capital_world", "TEXT");
            ensureColumn(st, "kingdoms", "capital_x", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "kingdoms", "capital_y", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "kingdoms", "capital_z", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "kingdoms", "capital_level", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "kingdoms", "capital_layout", "TEXT");
            ensureColumn(st, "kingdoms", "bought_land", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "towns", "layout", "TEXT");
            ensureColumn(st, "wars", "attacker_score", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(st, "wars", "defender_score", "INTEGER NOT NULL DEFAULT 0");
        }
    }

    /** Adds a column to an existing table if an older database doesn't have it yet. */
    private static void ensureColumn(Statement st, String table, String column, String definition) throws SQLException {
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return;
                }
            }
        }
        st.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
    }

    public synchronized void save(KingdomService kingdoms, ClaimMap claims, WarService wars,
                                  TitleService titles, ReputationService reputation) {
        try {
            connection.setAutoCommit(false);
            for (String table : new String[] {"kingdoms", "kingdom_members", "towns", "claims", "titles", "wars", "reputation"}) {
                try (Statement st = connection.createStatement()) {
                    st.executeUpdate("DELETE FROM " + table);
                }
            }
            saveKingdoms(kingdoms);
            saveClaims(claims);
            saveWars(wars);
            saveTitles(titles);
            saveReputation(reputation);
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw new IllegalStateException("Failed to save world state", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // nothing to do
            }
        }
    }

    private void saveKingdoms(KingdomService kingdoms) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO kingdoms (id, name, founder, founded_at, treasury, "
                        + "capital_world, capital_x, capital_y, capital_z, capital_level, capital_layout, bought_land) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
             PreparedStatement pm = connection.prepareStatement(
                     "INSERT INTO kingdom_members (kingdom_id, player_id, rank) VALUES (?, ?, ?)");
             PreparedStatement pt = connection.prepareStatement(
                     "INSERT INTO towns (kingdom_id, name, world, x, y, z, level, layout) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (Kingdom k : kingdoms.all()) {
                ps.setString(1, k.id().toString());
                ps.setString(2, k.name());
                ps.setString(3, k.founder().toString());
                ps.setLong(4, k.foundedAt().toEpochMilli());
                ps.setLong(5, k.treasury().balance().copper());
                City capital = k.capital().orElse(null);
                ps.setString(6, capital == null ? null : capital.world());
                ps.setInt(7, capital == null ? 0 : capital.x());
                ps.setInt(8, capital == null ? 0 : capital.y());
                ps.setInt(9, capital == null ? 0 : capital.z());
                ps.setInt(10, capital == null ? 0 : capital.level());
                ps.setString(11, capital == null ? null : capital.layoutText());
                ps.setInt(12, k.boughtLand());
                ps.executeUpdate();
                for (City c : k.cities()) {
                    if (c.equals(capital)) {
                        continue;
                    }
                    pt.setString(1, k.id().toString());
                    pt.setString(2, c.name());
                    pt.setString(3, c.world());
                    pt.setInt(4, c.x());
                    pt.setInt(5, c.y());
                    pt.setInt(6, c.z());
                    pt.setInt(7, c.level());
                    pt.setString(8, c.layoutText());
                    pt.addBatch();
                }
                for (Map.Entry<UUID, Rank> e : k.members().entrySet()) {
                    pm.setString(1, k.id().toString());
                    pm.setString(2, e.getKey().toString());
                    pm.setString(3, e.getValue().name());
                    pm.addBatch();
                }
            }
            pm.executeBatch();
            pt.executeBatch();
        }
    }

    private void saveClaims(ClaimMap claims) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO claims (world, cx, cz, kingdom_id) VALUES (?, ?, ?, ?)")) {
            for (Map.Entry<ChunkPos, UUID> e : claims.allClaims().entrySet()) {
                ps.setString(1, e.getKey().world());
                ps.setInt(2, e.getKey().x());
                ps.setInt(3, e.getKey().z());
                ps.setString(4, e.getValue().toString());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void saveWars(WarService wars) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO wars (id, attacker, defender, state, outcome, attacker_score, defender_score) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            for (War w : wars.all()) {
                ps.setString(1, w.id().toString());
                ps.setString(2, w.attacker().toString());
                ps.setString(3, w.defender().toString());
                ps.setString(4, w.state().name());
                ps.setString(5, w.outcome().map(Enum::name).orElse(null));
                ps.setInt(6, w.attackerScore());
                ps.setInt(7, w.defenderScore());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void saveTitles(TitleService titles) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO titles (player_id, title_id) VALUES (?, ?)")) {
            for (Map.Entry<UUID, Set<String>> e : titles.snapshot().entrySet()) {
                for (String titleId : e.getValue()) {
                    ps.setString(1, e.getKey().toString());
                    ps.setString(2, titleId);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private void saveReputation(ReputationService reputation) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO reputation (player_id, faction_id, score) VALUES (?, ?, ?)")) {
            for (Map.Entry<UUID, Map<String, Integer>> e : reputation.snapshot().entrySet()) {
                for (Map.Entry<String, Integer> s : e.getValue().entrySet()) {
                    ps.setString(1, e.getKey().toString());
                    ps.setString(2, s.getKey());
                    ps.setInt(3, s.getValue());
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    public synchronized void load(KingdomService kingdoms, ClaimMap claims, WarService wars,
                                  TitleService titles, ReputationService reputation) {
        try {
            loadKingdoms(kingdoms);
            loadTowns(kingdoms);
            loadClaims(claims);
            loadWars(wars);
            loadTitles(titles);
            loadReputation(reputation);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load world state", e);
        }
    }

    private void loadKingdoms(KingdomService kingdoms) throws SQLException {
        // members first, grouped by kingdom
        Map<UUID, Map<UUID, Rank>> membersByKingdom = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT kingdom_id, player_id, rank FROM kingdom_members")) {
            while (rs.next()) {
                membersByKingdom
                        .computeIfAbsent(UUID.fromString(rs.getString("kingdom_id")), k -> new LinkedHashMap<>())
                        .put(UUID.fromString(rs.getString("player_id")), Rank.valueOf(rs.getString("rank")));
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, founder, founded_at, treasury, "
                     + "capital_world, capital_x, capital_y, capital_z, capital_level, capital_layout, bought_land FROM kingdoms")) {
            while (rs.next()) {
                UUID id = UUID.fromString(rs.getString("id"));
                Map<UUID, Rank> members = membersByKingdom.getOrDefault(id, new LinkedHashMap<>());
                Kingdom kingdom = kingdoms.restore(id, rs.getString("name"), UUID.fromString(rs.getString("founder")),
                        Instant.ofEpochMilli(rs.getLong("founded_at")), members, rs.getLong("treasury"));
                kingdom.addBoughtLand(Math.max(0, rs.getInt("bought_land")));
                String world = rs.getString("capital_world");
                if (world != null) {
                    kingdom.foundCapital(City.stored(kingdom.name(), world, rs.getInt("capital_x"), rs.getInt("capital_y"),
                            rs.getInt("capital_z"), rs.getInt("capital_level"), rs.getString("capital_layout")));
                }
            }
        }
    }

    private void loadTowns(KingdomService kingdoms) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT kingdom_id, name, world, x, y, z, level, layout FROM towns ORDER BY rowid")) {
            while (rs.next()) {
                City town = City.stored(rs.getString("name"), rs.getString("world"), rs.getInt("x"), rs.getInt("y"),
                        rs.getInt("z"), rs.getInt("level"), rs.getString("layout"));
                kingdoms.byId(UUID.fromString(rs.getString("kingdom_id"))).ifPresent(k -> k.restoreTown(town));
            }
        }
    }

    private void loadClaims(ClaimMap claims) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT world, cx, cz, kingdom_id FROM claims")) {
            while (rs.next()) {
                claims.claim(new ChunkPos(rs.getString("world"), rs.getInt("cx"), rs.getInt("cz")),
                        UUID.fromString(rs.getString("kingdom_id")));
            }
        }
    }

    private void loadWars(WarService wars) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, attacker, defender, state, outcome, attacker_score, defender_score FROM wars")) {
            while (rs.next()) {
                String outcome = rs.getString("outcome");
                wars.restore(UUID.fromString(rs.getString("id")), UUID.fromString(rs.getString("attacker")),
                        UUID.fromString(rs.getString("defender")),
                        dev.minigame.rpg.kingdom.WarState.valueOf(rs.getString("state")),
                        outcome == null ? null : WarOutcome.valueOf(outcome),
                        rs.getInt("attacker_score"), rs.getInt("defender_score"));
            }
        }
    }

    private void loadTitles(TitleService titles) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT player_id, title_id FROM titles")) {
            while (rs.next()) {
                titles.restore(UUID.fromString(rs.getString("player_id")), rs.getString("title_id"));
            }
        }
    }

    private void loadReputation(ReputationService reputation) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT player_id, faction_id, score FROM reputation")) {
            while (rs.next()) {
                reputation.restore(UUID.fromString(rs.getString("player_id")),
                        rs.getString("faction_id"), rs.getInt("score"));
            }
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // nothing to do
        }
    }

    /** Persists where lairs stand and when they were last cleared (whole-table rewrite). */
    public synchronized void saveLairs(java.util.List<Lairs.Saved> lairs) {
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                st.executeUpdate(LAIRS);
                st.executeUpdate("DELETE FROM lairs");
            }
            try (var ps = connection.prepareStatement("INSERT INTO lairs VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                for (Lairs.Saved l : lairs) {
                    ps.setString(1, l.world());
                    ps.setInt(2, l.squareX());
                    ps.setInt(3, l.squareZ());
                    ps.setInt(4, l.attempt());
                    ps.setString(5, text(l.centre()));
                    ps.setString(6, text(l.chest()));
                    ps.setLong(7, l.clearedAt());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // nothing more we can do
            }
            throw new IllegalStateException("Could not save the lairs", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection is unusable anyway
            }
        }
    }

    public synchronized java.util.List<Lairs.Saved> loadLairs() {
        java.util.List<Lairs.Saved> out = new java.util.ArrayList<>();
        try (Statement st = connection.createStatement()) {
            st.executeUpdate(LAIRS);
            try (var rs = st.executeQuery("SELECT * FROM lairs")) {
                while (rs.next()) {
                    out.add(new Lairs.Saved(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4),
                            numbers(rs.getString(5)), numbers(rs.getString(6)), rs.getLong(7)));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load the lairs", e);
        }
        return out;
    }

    private static final String LAIRS = """
            CREATE TABLE IF NOT EXISTS lairs (
                world TEXT NOT NULL, square_x INTEGER NOT NULL, square_z INTEGER NOT NULL, attempt INTEGER NOT NULL,
                centre TEXT, chest TEXT, cleared_at INTEGER NOT NULL, PRIMARY KEY (world, square_x, square_z))""";

    private static String text(int[] xyz) {
        return xyz == null ? null : xyz[0] + "," + xyz[1] + "," + xyz[2];
    }

    private static int[] numbers(String text) {
        return text == null ? null : java.util.Arrays.stream(text.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    private static final String[] GUILDS = {"""
            CREATE TABLE IF NOT EXISTS guilds (id TEXT PRIMARY KEY, name TEXT NOT NULL, tag TEXT NOT NULL, leader TEXT NOT NULL,
                founded_at INTEGER NOT NULL, xp INTEGER NOT NULL, bank INTEGER NOT NULL)""", """
            CREATE TABLE IF NOT EXISTS guild_members (guild_id TEXT NOT NULL, player_id TEXT PRIMARY KEY, rank TEXT NOT NULL)"""};

    /** Persists every guild (whole-table rewrite). */
    public synchronized void saveGuilds(GuildService guilds) {
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                for (String table : GUILDS) {
                    st.executeUpdate(table);
                }
                st.executeUpdate("DELETE FROM guilds");
                st.executeUpdate("DELETE FROM guild_members");
            }
            try (PreparedStatement ps = connection.prepareStatement("INSERT INTO guilds VALUES (?, ?, ?, ?, ?, ?, ?)");
                 PreparedStatement pm = connection.prepareStatement("INSERT OR REPLACE INTO guild_members VALUES (?, ?, ?)")) {
                for (Guild g : guilds.all()) {
                    ps.setString(1, g.id().toString());
                    ps.setString(2, g.name());
                    ps.setString(3, g.tag());
                    ps.setString(4, g.leader().toString());
                    ps.setLong(5, g.foundedAt().toEpochMilli());
                    ps.setLong(6, g.xp());
                    ps.setLong(7, g.bank().balance().copper());
                    ps.addBatch();
                    for (Map.Entry<UUID, Rank> e : g.members().entrySet()) {
                        pm.setString(1, g.id().toString());
                        pm.setString(2, e.getKey().toString());
                        pm.setString(3, e.getValue().name());
                        pm.addBatch();
                    }
                }
                ps.executeBatch();
                pm.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw new IllegalStateException("Could not save the guilds", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection is unusable anyway
            }
        }
    }

    public synchronized void loadGuilds(GuildService guilds) {
        Map<UUID, Map<UUID, Rank>> members = new HashMap<>();
        try (Statement st = connection.createStatement()) {
            for (String table : GUILDS) {
                st.executeUpdate(table);
            }
            try (ResultSet rs = st.executeQuery("SELECT guild_id, player_id, rank FROM guild_members")) {
                while (rs.next()) {
                    members.computeIfAbsent(UUID.fromString(rs.getString(1)), g -> new HashMap<>())
                            .put(UUID.fromString(rs.getString(2)), Rank.valueOf(rs.getString(3)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT id, name, tag, leader, founded_at, xp, bank FROM guilds")) {
                while (rs.next()) {
                    UUID id = UUID.fromString(rs.getString(1));
                    guilds.restore(id, rs.getString(2), rs.getString(3), UUID.fromString(rs.getString(4)),
                            Instant.ofEpochMilli(rs.getLong(5)), rs.getLong(6), rs.getLong(7), members.getOrDefault(id, Map.of()));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load the guilds", e);
        }
    }

    /** Persists the market's price multipliers and inflation index (whole-table rewrite). */
    public synchronized void saveMarket(dev.minigame.rpg.economy.Market market) {
        var snap = market.snapshot();
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("DELETE FROM market_goods");
                st.executeUpdate("DELETE FROM market_meta");
            }
            try (var ps = connection.prepareStatement("INSERT INTO market_goods (good_id, multiplier) VALUES (?, ?)")) {
                for (var e : snap.multipliers().entrySet()) {
                    ps.setString(1, e.getKey());
                    ps.setDouble(2, e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (var ps = connection.prepareStatement("INSERT INTO market_meta (k, v) VALUES ('inflation', ?)")) {
                ps.setDouble(1, snap.inflationIndex());
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // nothing more we can do
            }
            throw new IllegalStateException("Could not save the market", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection is unusable anyway
            }
        }
    }

    /** Restores saved market state onto {@code market}; a fresh database leaves it at base prices. */
    public synchronized void loadMarket(dev.minigame.rpg.economy.Market market) {
        java.util.Map<String, Double> mults = new java.util.HashMap<>();
        double inflation = market.inflationIndex();
        try (Statement st = connection.createStatement()) {
            try (var rs = st.executeQuery("SELECT good_id, multiplier FROM market_goods")) {
                while (rs.next()) {
                    mults.put(rs.getString(1), rs.getDouble(2));
                }
            }
            try (var rs = st.executeQuery("SELECT v FROM market_meta WHERE k = 'inflation'")) {
                if (rs.next()) {
                    inflation = rs.getDouble(1);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load the market", e);
        }
        market.restore(new dev.minigame.rpg.economy.Market.Snapshot(mults, inflation));
    }

    private static final String[] SHOPS = {"""
            CREATE TABLE IF NOT EXISTS player_shops (world TEXT NOT NULL, sign_x INTEGER NOT NULL, sign_y INTEGER NOT NULL,
                sign_z INTEGER NOT NULL, chest_x INTEGER NOT NULL, chest_y INTEGER NOT NULL, chest_z INTEGER NOT NULL,
                owner TEXT NOT NULL, mode TEXT NOT NULL, lot INTEGER NOT NULL, price INTEGER NOT NULL, kind BLOB NOT NULL,
                stock INTEGER NOT NULL, PRIMARY KEY (world, sign_x, sign_y, sign_z))""", """
            CREATE TABLE IF NOT EXISTS shop_tills (owner TEXT PRIMARY KEY, copper INTEGER NOT NULL)"""};

    /** Persists every player shop and till (whole-table rewrite). */
    public synchronized void saveShops(java.util.Collection<dev.minigame.rpg.shop.ShopRecord> shops, Map<UUID, Long> tills) {
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                for (String table : SHOPS) {
                    st.executeUpdate(table);
                }
                st.executeUpdate("DELETE FROM player_shops");
                st.executeUpdate("DELETE FROM shop_tills");
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT OR REPLACE INTO player_shops VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
                 PreparedStatement pt = connection.prepareStatement("INSERT INTO shop_tills VALUES (?, ?)")) {
                for (var s : shops) {
                    ps.setString(1, s.world());
                    ps.setInt(2, s.signX());
                    ps.setInt(3, s.signY());
                    ps.setInt(4, s.signZ());
                    ps.setInt(5, s.chestX());
                    ps.setInt(6, s.chestY());
                    ps.setInt(7, s.chestZ());
                    ps.setString(8, s.owner().toString());
                    ps.setString(9, s.mode().name());
                    ps.setInt(10, s.lot());
                    ps.setLong(11, s.price());
                    ps.setBytes(12, s.kind());
                    ps.setInt(13, s.stock());
                    ps.addBatch();
                }
                for (var e : tills.entrySet()) {
                    pt.setString(1, e.getKey().toString());
                    pt.setLong(2, e.getValue());
                    pt.addBatch();
                }
                ps.executeBatch();
                pt.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            rollbackQuietly();
            throw new IllegalStateException("Could not save the player shops", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection is unusable anyway
            }
        }
    }

    public synchronized java.util.List<dev.minigame.rpg.shop.ShopRecord> loadShops() {
        java.util.List<dev.minigame.rpg.shop.ShopRecord> out = new java.util.ArrayList<>();
        try (Statement st = connection.createStatement()) {
            for (String table : SHOPS) {
                st.executeUpdate(table);
            }
            try (ResultSet rs = st.executeQuery("SELECT * FROM player_shops")) {
                while (rs.next()) {
                    out.add(new dev.minigame.rpg.shop.ShopRecord(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4),
                            rs.getInt(5), rs.getInt(6), rs.getInt(7), UUID.fromString(rs.getString(8)),
                            dev.minigame.rpg.shop.ShopOffer.Mode.valueOf(rs.getString(9)), rs.getInt(10), rs.getLong(11),
                            rs.getBytes(12), rs.getInt(13)));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load the player shops", e);
        }
        return out;
    }

    public synchronized Map<UUID, Long> loadTills() {
        Map<UUID, Long> out = new HashMap<>();
        try (Statement st = connection.createStatement()) {
            for (String table : SHOPS) {
                st.executeUpdate(table);
            }
            try (ResultSet rs = st.executeQuery("SELECT owner, copper FROM shop_tills")) {
                while (rs.next()) {
                    out.put(UUID.fromString(rs.getString(1)), rs.getLong(2));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load the shop tills", e);
        }
        return out;
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // nothing to do
        }
    }
}
