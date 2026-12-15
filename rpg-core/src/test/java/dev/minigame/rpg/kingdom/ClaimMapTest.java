package dev.minigame.rpg.kingdom;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClaimMapTest {

    private static ChunkPos chunk(int x, int z) {
        return new ChunkPos("world", x, z);
    }

    @Test
    void claimingRecordsTheOwner() {
        ClaimMap map = new ClaimMap();
        UUID k = UUID.randomUUID();
        map.claim(chunk(0, 0), k);
        assertTrue(map.isClaimed(chunk(0, 0)));
        assertEquals(k, map.owner(chunk(0, 0)).orElseThrow());
        assertEquals(1, map.count(k));
    }

    @Test
    void twoKingdomsCannotOwnTheSameChunk() {
        ClaimMap map = new ClaimMap();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        map.claim(chunk(1, 1), a);
        assertThrows(IllegalStateException.class, () -> map.claim(chunk(1, 1), b));
        assertEquals(a, map.owner(chunk(1, 1)).orElseThrow(), "original owner kept");
    }

    @Test
    void reClaimingYourOwnChunkIsANoOp() {
        ClaimMap map = new ClaimMap();
        UUID a = UUID.randomUUID();
        map.claim(chunk(2, 2), a);
        assertDoesNotThrow(() -> map.claim(chunk(2, 2), a));
        assertEquals(1, map.count(a));
    }

    @Test
    void sameCoordsInDifferentWorldsDoNotCollide() {
        ClaimMap map = new ClaimMap();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        map.claim(new ChunkPos("overworld", 0, 0), a);
        assertDoesNotThrow(() -> map.claim(new ChunkPos("nether", 0, 0), b));
    }

    @Test
    void unclaimOnlyReleasesYourOwnChunk() {
        ClaimMap map = new ClaimMap();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        map.claim(chunk(3, 3), a);
        map.unclaim(chunk(3, 3), b);
        assertTrue(map.isClaimed(chunk(3, 3)), "b does not own it, so nothing released");
        map.unclaim(chunk(3, 3), a);
        assertFalse(map.isClaimed(chunk(3, 3)));
    }

    @Test
    void releaseAllFreesEveryChunkOfAKingdom() {
        ClaimMap map = new ClaimMap();
        UUID a = UUID.randomUUID();
        map.claim(chunk(0, 0), a);
        map.claim(chunk(0, 1), a);
        map.claim(chunk(0, 2), a);
        assertEquals(3, map.claimsOf(a).size());
        map.releaseAll(a);
        assertEquals(0, map.count(a));
    }

    @Test
    void claimingAnAreaTakesTheSurroundingChunksButNeverSomeoneElses() {
        ClaimMap map = new ClaimMap();
        java.util.UUID us = java.util.UUID.randomUUID();
        java.util.UUID them = java.util.UUID.randomUUID();
        map.claim(new ChunkPos("world", 12, 10), them);
        map.claim(new ChunkPos("world", 10, 10), us);

        ClaimMap.AreaClaim result = map.claimArea(new ChunkPos("world", 10, 10), 2, us);

        assertEquals(new ClaimMap.AreaClaim(23, 1, 1), result);
        assertEquals(24, map.count(us));
        assertEquals(them, map.owner(new ChunkPos("world", 12, 10)).orElseThrow());
        assertEquals(us, map.owner(new ChunkPos("world", 8, 12)).orElseThrow());
        assertTrue(map.owner(new ChunkPos("world", 13, 10)).isEmpty());
    }

    @Test
    void anAreaCannotBeClaimedFromInsideAnotherKingdom() {
        ClaimMap map = new ClaimMap();
        java.util.UUID us = java.util.UUID.randomUUID();
        map.claim(new ChunkPos("world", 0, 0), java.util.UUID.randomUUID());
        assertThrows(IllegalStateException.class, () -> map.claimArea(new ChunkPos("world", 0, 0), 2, us));
        assertEquals(0, map.count(us), "nothing is taken");
    }
}
