package dev.minigame.rpg.kingdom;

import java.util.UUID;

/**
 * The land around the place everyone arrives at, which is nobody's. Close by, nothing can be built,
 * broken or fought over; further out people may build, but no kingdom can claim it or found a city there.
 */
public final class SpawnZone {

    /** Chunks from the middle that are kept as they are: 3 makes a 7x7 square. */
    public static final int GUARDED = 3;
    /** Chunks from the middle that can't be claimed. */
    public static final int RESERVED = 8;

    /** Stands in for the owner of the guarded land, so that it's nobody's to change. */
    public static final UUID NOBODY = new UUID(0, 0);

    private volatile ChunkPos middle;

    /** Puts the middle of the zone in this chunk. */
    public void moveTo(ChunkPos chunk) {
        middle = chunk;
    }

    /** True where nobody may change or hurt anything. */
    public boolean guards(ChunkPos chunk) {
        return within(chunk, GUARDED);
    }

    /** True where no kingdom may own land. */
    public boolean reserves(ChunkPos chunk) {
        return within(chunk, RESERVED);
    }

    private boolean within(ChunkPos chunk, int radius) {
        ChunkPos m = middle;
        return m != null && Math.abs(chunk.x() - m.x()) <= radius && Math.abs(chunk.z() - m.z()) <= radius
                && m.world().equals(chunk.world());
    }
}
