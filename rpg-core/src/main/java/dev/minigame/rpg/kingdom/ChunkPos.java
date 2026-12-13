package dev.minigame.rpg.kingdom;

import java.util.Objects;

/**
 * A single Minecraft chunk, identified by its world name and chunk coordinates (each chunk is
 * 16x16 blocks). Claims are made one chunk at a time, so this is the unit of territory. World-aware
 * so two kingdoms in different worlds never collide on the same (x, z).
 */
public record ChunkPos(String world, int x, int z) {

    public ChunkPos {
        Objects.requireNonNull(world, "world");
    }
}
