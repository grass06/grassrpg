package dev.minigame.rpg.worldgen;

import java.util.Random;

/**
 * Turns a seed (a kingdom's id makes a good one) and the size of its claimed territory into a
 * {@link Blueprint}. Deterministic — the same seed always yields the same kingdom — while different
 * seeds vary the palette, the courtyard and keep dimensions, the wall height and the gate side, so
 * no two kingdoms look alike. The courtyard grows with the number of claimed chunks.
 */
public final class KingdomGenerator {

    private KingdomGenerator() {
    }

    public static Blueprint generate(long seed, int areaChunks) {
        Random r = new Random(seed);
        Palette palette = Palettes.forSeed(seed);

        int base = 7 + Math.min(Math.max(areaChunks, 1), 16); // 8..23, grows with claims
        int halfWidth = base + r.nextInt(5);
        int halfLength = base + r.nextInt(5);
        int wallHeight = 4 + r.nextInt(3); // 4..6

        int keepHalfWidth = 2 + r.nextInt(Math.max(1, halfWidth / 3));
        int keepHalfLength = 2 + r.nextInt(Math.max(1, halfLength / 3));
        int keepHeight = wallHeight + 2 + r.nextInt(4); // always taller than the wall

        GateSide gate = GateSide.values()[r.nextInt(GateSide.values().length)];

        return new Blueprint(palette, halfWidth, halfLength, wallHeight,
                new Blueprint.Keep(keepHalfWidth, keepHalfLength, keepHeight), gate);
    }
}
