package dev.minigame.rpg.life;

import java.util.Objects;
import java.util.UUID;

/**
 * The who of an NPC — stable identity used by the relationship graph, routines and dialogue. Kept
 * separate from the spawned entity so an NPC's life exists whether or not it is currently loaded in
 * the world.
 *
 * @param id   stable identity key
 * @param name the NPC's name
 * @param role their trade/role, e.g. "village baker"
 * @param age  their age in years (children vs adults inform family and routine)
 */
public record NpcIdentity(UUID id, String name, String role, int age) {

    public NpcIdentity {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(role, "role");
        if (age < 0) {
            throw new IllegalArgumentException("age must not be negative");
        }
    }

    public boolean isChild() {
        return age < 16;
    }
}
