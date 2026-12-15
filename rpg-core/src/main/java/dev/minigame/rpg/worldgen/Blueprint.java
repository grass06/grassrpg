package dev.minigame.rpg.worldgen;

/**
 * A deterministic plan for a kingdom's keep and walls, all measured as half-extents in blocks from a
 * central origin (so the runtime builder just needs the centre location). Being a record, two
 * blueprints from the same seed are equal — the property the generator's tests lean on.
 *
 * @param palette    the materials to build from
 * @param halfWidth  half the walled courtyard's width (X), in blocks
 * @param halfLength half the walled courtyard's length (Z), in blocks
 * @param wallHeight height of the perimeter wall
 * @param keep       the central keep's dimensions
 * @param gate       which wall the gate opens on
 */
public record Blueprint(Palette palette, int halfWidth, int halfLength, int wallHeight, Keep keep, GateSide gate) {

    /** Half the width of everything built, corner towers included. */
    public int footprintHalfWidth() {
        return halfWidth + 1;
    }

    /** Half the length of everything built, corner towers included. */
    public int footprintHalfLength() {
        return halfLength + 1;
    }

    /** Height of the tallest part: the crowned keep or the capped towers. */
    public int totalHeight() {
        return Math.max(keep.height() + 2, wallHeight + 4);
    }

    /** The central keep. */
    public record Keep(int halfWidth, int halfLength, int height) {
    }
}
