package dev.minigame.rpg.kingdom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Tracks which kingdom owns which chunk. Each chunk has at most one owner, so no two kingdoms can
 * ever claim the same ground: {@link #claim} rejects a chunk already owned by a different kingdom.
 * Claiming a chunk you already own is a no-op, so re-claiming is harmless.
 */
public final class ClaimMap {

    private final Map<ChunkPos, UUID> owners = new ConcurrentHashMap<>();

    public Optional<UUID> owner(ChunkPos chunk) {
        return Optional.ofNullable(owners.get(chunk));
    }

    public boolean isClaimed(ChunkPos chunk) {
        return owners.containsKey(chunk);
    }

    /**
     * Claim {@code chunk} for {@code kingdomId}. Throws {@link IllegalStateException} if the chunk is
     * already owned by a different kingdom; does nothing if it is already owned by this one.
     */
    public void claim(ChunkPos chunk, UUID kingdomId) {
        Objects.requireNonNull(chunk, "chunk");
        Objects.requireNonNull(kingdomId, "kingdomId");
        UUID current = owners.putIfAbsent(chunk, kingdomId);
        if (current != null && !current.equals(kingdomId)) {
            throw new IllegalStateException("chunk " + chunk + " is already claimed by another kingdom");
        }
    }

    /**
     * What claiming an area did: chunks newly claimed, already ours, skipped as another kingdom's,
     * skipped because nobody may have them, and left because the limit was reached.
     */
    public record AreaClaim(int claimed, int alreadyOurs, int foreign, int reserved, int overLimit) {
    }

    /**
     * Claim the square of chunks within {@code radius} of {@code centre} (2 = 5x5), the nearest first,
     * but no more than {@code limit} new ones. Chunks of other kingdoms and those {@code reserved} for
     * nobody are left alone. Throws {@link IllegalStateException}, claiming nothing, if the centre
     * itself belongs to another kingdom.
     */
    public synchronized AreaClaim claimArea(ChunkPos centre, int radius, UUID kingdomId, int limit, Predicate<ChunkPos> reserved) {
        if (owner(centre).filter(o -> !o.equals(kingdomId)).isPresent()) {
            throw new IllegalStateException("chunk " + centre + " is already claimed by another kingdom");
        }
        List<ChunkPos> area = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                area.add(new ChunkPos(centre.world(), centre.x() + dx, centre.z() + dz));
            }
        }
        area.sort(Comparator.comparingInt(c -> Math.max(Math.abs(c.x() - centre.x()), Math.abs(c.z() - centre.z()))));
        int claimed = 0;
        int ours = 0;
        int foreign = 0;
        int kept = 0;
        int over = 0;
        for (ChunkPos chunk : area) {
            UUID current = owners.get(chunk);
            if (current != null) {
                if (current.equals(kingdomId)) {
                    ours++;
                } else {
                    foreign++;
                }
            } else if (reserved.test(chunk)) {
                kept++;
            } else if (claimed >= limit) {
                over++;
            } else {
                claim(chunk, kingdomId);
                claimed++;
            }
        }
        return new AreaClaim(claimed, ours, foreign, kept, over);
    }

    /** Release a chunk only if it is owned by the given kingdom. */
    public void unclaim(ChunkPos chunk, UUID kingdomId) {
        owners.remove(chunk, kingdomId);
    }

    /** Release every chunk owned by a kingdom (e.g. when it disbands). */
    public void releaseAll(UUID kingdomId) {
        owners.values().removeIf(owner -> owner.equals(kingdomId));
    }

    public Set<ChunkPos> claimsOf(UUID kingdomId) {
        Set<ChunkPos> result = owners.entrySet().stream()
                .filter(e -> e.getValue().equals(kingdomId))
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(HashSet::new));
        return Collections.unmodifiableSet(result);
    }

    public int count(UUID kingdomId) {
        return (int) owners.values().stream().filter(owner -> owner.equals(kingdomId)).count();
    }

    /** A snapshot of every claim (chunk -> owning kingdom), for persistence. */
    public Map<ChunkPos, UUID> allClaims() {
        return Map.copyOf(owners);
    }
}
