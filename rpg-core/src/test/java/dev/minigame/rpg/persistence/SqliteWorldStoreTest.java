package dev.minigame.rpg.persistence;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.reputation.ReputationService;
import dev.minigame.rpg.reputation.ReputationTier;
import dev.minigame.rpg.title.TitleService;
import dev.minigame.rpg.title.Titles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteWorldStoreTest {

    @Test
    void savesAndReloadsTheWholeWorld(@TempDir Path dir) {
        Path db = dir.resolve("world.db");

        TitleService titles = new TitleService();
        ClaimMap claims = new ClaimMap();
        KingdomService kingdoms = new KingdomService(titles, claims);
        WarService wars = new WarService();
        ReputationService reputation = new ReputationService();

        UUID king = UUID.randomUUID();
        UUID officer = UUID.randomUUID();
        Kingdom avalon = kingdoms.create("Avalon", king);           // first -> First King
        kingdoms.join(avalon.id(), officer, Rank.OFFICER);
        avalon.treasury().deposit(Money.of(0, 5, 0, 0));            // 5 gold
        avalon.addBoughtLand(7);
        claims.claim(new ChunkPos("world", 1, 2), avalon.id());
        claims.claim(new ChunkPos("world", 1, 3), avalon.id());

        avalon.foundCapital(dev.minigame.rpg.kingdom.City.founded("Avalon", "world", 24, 70, -40));
        avalon.expandCapital();
        avalon.expandCapital();
        avalon.foundTown(dev.minigame.rpg.kingdom.City.founded("Zeta", "world", 224, 71, -40));
        avalon.markBuilt("Avalon", 2, 70);
        avalon.markBuilt("Zeta", 5, 71);
        avalon.foundTown(dev.minigame.rpg.kingdom.City.founded("Alpha", "world", 424, 72, -40));
        avalon.expandTown("Zeta");

        UUID king2 = UUID.randomUUID();
        Kingdom camelot = kingdoms.create("Camelot", king2);
        War war = wars.declare(avalon.id(), camelot.id());
        wars.activate(war.id());
        wars.recordKill(avalon.id(), camelot.id(), true);   // 3 points
        wars.recordKill(camelot.id(), avalon.id(), false);  // 1 point

        reputation.adjust(king, "avalon", 600);
        reputation.adjust(king, "camelot", -300);

        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.save(kingdoms, claims, wars, titles, reputation);
        }

        // Fresh services, load from disk.
        TitleService t2 = new TitleService();
        ClaimMap c2 = new ClaimMap();
        KingdomService k2 = new KingdomService(t2, c2);
        WarService w2 = new WarService();
        ReputationService r2 = new ReputationService();
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.load(k2, c2, w2, t2, r2);
        }

        Kingdom loadedAvalon = k2.byName("Avalon").orElseThrow();
        assertEquals(avalon.id(), loadedAvalon.id());
        assertEquals(king, loadedAvalon.founder());
        assertEquals(Rank.FOUNDER, loadedAvalon.rankOf(king).orElseThrow());
        assertEquals(Rank.OFFICER, loadedAvalon.rankOf(officer).orElseThrow());
        assertEquals(Money.of(0, 5, 0, 0), loadedAvalon.treasury().balance());
        assertEquals(7, loadedAvalon.boughtLand());
        assertEquals(avalon.capital(), loadedAvalon.capital());
        assertEquals(avalon.cities(), loadedAvalon.cities(), "same cities in the same order");
        assertTrue(k2.byName("Camelot").orElseThrow().capital().isEmpty());
        assertEquals(2, c2.count(loadedAvalon.id()));
        assertEquals(loadedAvalon.id(), c2.owner(new ChunkPos("world", 1, 2)).orElseThrow());
        assertSame(loadedAvalon, k2.kingdomOf(officer).orElseThrow());

        assertEquals(king, t2.holderOf(Titles.FIRST_KING.id()).orElseThrow(), "First King persisted");

        War loadedWar = w2.ongoingWarBetween(loadedAvalon.id(), k2.byName("Camelot").orElseThrow().id()).orElseThrow();
        assertEquals(3, loadedWar.attackerScore(), "war score survives a restart");
        assertEquals(1, loadedWar.defenderScore());
        assertEquals(dev.minigame.rpg.kingdom.WarState.ACTIVE, loadedWar.state());

        assertEquals(ReputationTier.TRUSTED, r2.tier(king, "avalon"));
        assertEquals(-300, r2.score(king, "camelot"));
    }

    @Test
    void endedWarKeepsItsOutcome(@TempDir Path dir) {
        Path db = dir.resolve("world.db");
        TitleService titles = new TitleService();
        ClaimMap claims = new ClaimMap();
        KingdomService kingdoms = new KingdomService(titles, claims);
        WarService wars = new WarService();
        ReputationService reputation = new ReputationService();

        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        War war = wars.declare(a, b);
        wars.end(war.id(), WarOutcome.ATTACKER_VICTORY);

        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.save(kingdoms, claims, wars, titles, reputation);
        }
        WarService w2 = new WarService();
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.load(new KingdomService(new TitleService(), new ClaimMap()), new ClaimMap(), w2,
                    new TitleService(), new ReputationService());
        }
        War loaded = w2.byId(war.id()).orElseThrow();
        assertEquals(dev.minigame.rpg.kingdom.WarState.ENDED, loaded.state());
        assertEquals(WarOutcome.ATTACKER_VICTORY, loaded.outcome().orElseThrow());
    }

    @Test
    void savesAndReloadsTheMarket(@TempDir Path dir) {
        Path db = dir.resolve("world.db");
        dev.minigame.rpg.economy.Market market = dev.minigame.rpg.economy.Goods.newMarket();
        market.buy("minecraft:bread", 40);
        market.mint(Money.ofCopper(200_000_000));
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.saveMarket(market);
        }
        dev.minigame.rpg.economy.Market reloaded = dev.minigame.rpg.economy.Goods.newMarket();
        try (SqliteWorldStore store = new SqliteWorldStore(db)) {
            store.loadMarket(reloaded);
        }
        assertEquals(market.price("minecraft:bread"), reloaded.price("minecraft:bread"));
        assertEquals(market.inflationIndex(), reloaded.inflationIndex(), 1e-12);
    }

    @Test
    void playerShopsAndTillsSurviveARestart(@TempDir Path dir) {
        UUID owner = UUID.randomUUID();
        var shop = new dev.minigame.rpg.shop.ShopRecord("world", 1, 64, 2, 1, 64, 3, owner,
                dev.minigame.rpg.shop.ShopOffer.Mode.BUY, 16, 500, new byte[] {1, 2, 3}, 40);
        try (SqliteWorldStore store = new SqliteWorldStore(dir.resolve("world.db"))) {
            store.saveShops(java.util.List.of(shop), java.util.Map.of(owner, 1234L));
        }
        try (SqliteWorldStore store = new SqliteWorldStore(dir.resolve("world.db"))) {
            var shops = store.loadShops();
            assertEquals(1, shops.size());
            var back = shops.get(0);
            assertEquals(owner, back.owner());
            assertEquals(dev.minigame.rpg.shop.ShopOffer.Mode.BUY, back.mode());
            assertEquals(16, back.lot());
            assertEquals(500, back.price());
            assertEquals(3, back.chestZ());
            assertEquals(40, back.stock());
            assertArrayEquals(new byte[] {1, 2, 3}, back.kind());
            assertEquals(java.util.Map.of(owner, 1234L), store.loadTills());
        }
    }
}
