package dev.minigame.rpg.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The social web between NPCs. Linking A to B with a {@link RelationType} automatically records the
 * matching counterpart on B (e.g. linking A as PARENT of B records B as CHILD of A), so the graph is
 * always consistent from both sides. An NPC can hold at most one relation to any given other NPC;
 * re-linking overwrites it.
 */
public final class RelationshipGraph {

    /** per-NPC map of other-NPC -> how the other relates to this NPC. */
    private final Map<UUID, Map<UUID, RelationType>> edges = new ConcurrentHashMap<>();

    public void link(UUID a, UUID b, RelationType aToB) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Objects.requireNonNull(aToB, "aToB");
        if (a.equals(b)) {
            throw new IllegalArgumentException("an NPC cannot have a relationship with itself");
        }
        edges.computeIfAbsent(a, k -> new ConcurrentHashMap<>()).put(b, aToB);
        edges.computeIfAbsent(b, k -> new ConcurrentHashMap<>()).put(a, aToB.counterpart());
    }

    /** How {@code b} relates to {@code a} (i.e. b is a's ___), if at all. */
    public Optional<RelationType> relation(UUID a, UUID b) {
        Map<UUID, RelationType> m = edges.get(a);
        return m == null ? Optional.empty() : Optional.ofNullable(m.get(b));
    }

    public List<UUID> relativesOfType(UUID id, RelationType type) {
        Map<UUID, RelationType> m = edges.get(id);
        if (m == null) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>();
        m.forEach((other, rel) -> {
            if (rel == type) {
                out.add(other);
            }
        });
        return out;
    }

    public Optional<UUID> spouseOf(UUID id) {
        List<UUID> spouses = relativesOfType(id, RelationType.SPOUSE);
        return spouses.isEmpty() ? Optional.empty() : Optional.of(spouses.get(0));
    }

    public List<UUID> childrenOf(UUID id) {
        return relativesOfType(id, RelationType.CHILD);
    }

    public List<UUID> parentsOf(UUID id) {
        return relativesOfType(id, RelationType.PARENT);
    }

    public List<UUID> siblingsOf(UUID id) {
        return relativesOfType(id, RelationType.SIBLING);
    }

    public List<UUID> friendsOf(UUID id) {
        return relativesOfType(id, RelationType.FRIEND);
    }

    public List<UUID> rivalsOf(UUID id) {
        return relativesOfType(id, RelationType.RIVAL);
    }

    /** All of an NPC's relations: other-NPC -> how they relate to this one. */
    public Map<UUID, RelationType> relationsOf(UUID id) {
        Map<UUID, RelationType> m = edges.get(id);
        return m == null ? Map.of() : Map.copyOf(m);
    }
}
