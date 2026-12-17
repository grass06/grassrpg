package dev.minigame.rpg.kingdom;

import dev.minigame.rpg.economy.Money;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * What a victor takes. The loser pays {@link #TRIBUTE_PERCENT}% of its treasury, and the winner
 * annexes up to {@link #MAX_ANNEXED} of the loser's chunks: those nearest the winner's own land, so
 * borders move the way a war would move them. Chunks in worlds where the winner holds no land are
 * never annexed.
 */
public final class WarSpoils {

    public static final int TRIBUTE_PERCENT = 25;
    public static final int MAX_ANNEXED = 3;

    private WarSpoils() {
    }

    public record Settlement(Money tribute, List<ChunkPos> annexed) {
        public Settlement {
            annexed = List.copyOf(annexed);
        }
    }

    /** Applies the spoils of {@code winner}'s victory over {@code loser} and reports what moved. */
    public static Settlement settle(Kingdom winner, Kingdom loser, ClaimMap claims) {
        Money tribute = Money.ofCopper(loser.treasury().balance().copper() * TRIBUTE_PERCENT / 100);
        if (!tribute.isZero()) {
            loser.treasury().withdraw(tribute);
            winner.treasury().deposit(tribute);
        }

        Set<ChunkPos> ours = claims.claimsOf(winner.id());
        List<ChunkPos> candidates = new ArrayList<>();
        // The cities of kingdoms that were always there stay whole, and so does the land of whoever fought them.
        boolean borders = !winner.natural() && !loser.natural();
        for (ChunkPos c : claims.claimsOf(loser.id())) {
            if (borders && distanceTo(c, ours) < Long.MAX_VALUE) {
                candidates.add(c);
            }
        }
        candidates.sort(Comparator.comparingLong((ChunkPos c) -> distanceTo(c, ours))
                .thenComparing(ChunkPos::world).thenComparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
        List<ChunkPos> annexed = new ArrayList<>(candidates.subList(0, Math.min(MAX_ANNEXED, candidates.size())));
        for (ChunkPos c : annexed) {
            claims.unclaim(c, loser.id());
            claims.claim(c, winner.id());
        }
        return new Settlement(tribute, annexed);
    }

    /** Squared chunk distance from {@code c} to the nearest of {@code land} in the same world. */
    private static long distanceTo(ChunkPos c, Set<ChunkPos> land) {
        long best = Long.MAX_VALUE;
        for (ChunkPos o : land) {
            if (o.world().equals(c.world())) {
                long dx = o.x() - c.x();
                long dz = o.z() - c.z();
                best = Math.min(best, dx * dx + dz * dz);
            }
        }
        return best;
    }
}
