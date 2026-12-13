package dev.minigame.rpg.life;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A runtime home for the NPCs' lives: a directory of {@link NpcIdentity} by id, the
 * {@link RelationshipGraph} between them, and each one's personality and {@link DailyRoutine}. This
 * is the shared world the {@link PersonaFactory} reads when building an NPC's persona. In memory for
 * now; persistence lands with project 5's storage pass.
 */
public final class Village {

    private final Map<UUID, NpcIdentity> directory = new ConcurrentHashMap<>();
    private final Map<UUID, String> personalities = new ConcurrentHashMap<>();
    private final Map<UUID, DailyRoutine> routines = new ConcurrentHashMap<>();
    private final RelationshipGraph graph = new RelationshipGraph();

    public void add(NpcIdentity identity, String personality, DailyRoutine routine) {
        directory.put(identity.id(), identity);
        personalities.put(identity.id(), personality);
        routines.put(identity.id(), routine);
    }

    public RelationshipGraph graph() {
        return graph;
    }

    public Map<UUID, NpcIdentity> directory() {
        return directory;
    }

    public Optional<NpcIdentity> identity(UUID id) {
        return Optional.ofNullable(directory.get(id));
    }

    public String personality(UUID id) {
        return personalities.getOrDefault(id, "an ordinary villager");
    }

    public DailyRoutine routine(UUID id) {
        return routines.get(id);
    }

    /**
     * Give {@code self} a small family that lives in the same village: a spouse and one child, linked
     * both ways in the graph and added to the directory with their own routines. A light touch so a
     * freshly spawned NPC already has people to talk about.
     */
    public void generateFamily(NpcIdentity self, String spouseName, String childName, String home) {
        NpcIdentity spouse = new NpcIdentity(UUID.randomUUID(), spouseName, "homemaker", Math.max(18, self.age() - 1));
        NpcIdentity child = new NpcIdentity(UUID.randomUUID(), childName, "child", Math.min(12, Math.max(1, self.age() - 22)));
        add(spouse, "warm and steady", Routines.villager(home, home));
        add(child, "curious and playful", Routines.villager(home, home));
        graph.link(self.id(), spouse.id(), RelationType.SPOUSE);
        graph.link(child.id(), self.id(), RelationType.PARENT);     // self is the child's parent
        graph.link(child.id(), spouse.id(), RelationType.PARENT);   // spouse too
    }
}
