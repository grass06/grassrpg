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

    /** Blocks the walls move outward per level; more than a tower's width, so new towers clear old ones. */
    private static final int GROWTH_PER_LEVEL = 4;
    private static final int KEEP_GROWTH_PER_LEVEL = 3;

    /**
     * A kingdom's capital at {@code level} (1 and up). Every level is the same castle grown larger:
     * the walls move out and up and the keep gains a storey, while its style, gate and keep outline stay.
     */
    public static Blueprint forLevel(long seed, int level) {
        Blueprint first = generate(seed, 1);
        int steps = level - 1;
        Blueprint.Keep k = first.keep();
        return new Blueprint(first.palette(), first.halfWidth() + GROWTH_PER_LEVEL * steps,
                first.halfLength() + GROWTH_PER_LEVEL * steps, first.wallHeight() + steps / 2,
                new Blueprint.Keep(k.halfWidth(), k.halfLength(), k.height() + KEEP_GROWTH_PER_LEVEL * steps),
                first.gate());
    }

    /**
     * A city other than the capital: built from the kingdom's materials so it clearly belongs, with a
     * shape of its own decided by where it stands.
     */
    public static Blueprint forTown(long kingdomSeed, int x, int z, int level) {
        long own = kingdomSeed ^ (x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL);
        Blueprint bp = forLevel(own, level);
        return new Blueprint(Palettes.forSeed(kingdomSeed), bp.halfWidth(), bp.halfLength(), bp.wallHeight(),
                bp.keep(), bp.gate());
    }

    /**
     * The map of a city.
     *
     * @param oldCastle the size of its castle if it was built before cities had streets and houses;
     *                  that castle is left as it is and the city laid out around it. 0 otherwise
     */
    public static CityLayout layout(long kingdomSeed, boolean capital, int x, int z, int oldCastle) {
        return layout(kingdomSeed, capital, x, z, oldCastle, 1);
    }

    /** @param districts how many there are around the inner one */
    public static CityLayout layout(long kingdomSeed, boolean capital, int x, int z, int oldCastle, int districts) {
        return layout(kingdomSeed, capital, x, z, oldCastle, districts, dev.minigame.rpg.kingdom.City.PLAN);
    }

    /** @param plan how the plots are dealt out, see {@link dev.minigame.rpg.kingdom.City#plan()} */
    public static CityLayout layout(long kingdomSeed, boolean capital, int x, int z, int oldCastle, int districts, int plan) {
        Blueprint bp = capital ? forLevel(kingdomSeed, Math.max(1, oldCastle))
                : forTown(kingdomSeed, x, z, Math.max(1, oldCastle));
        long own = kingdomSeed * 31 + x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL;
        if (oldCastle > 0) {
            return new CityLayout(bp.footprintHalfWidth(), bp.footprintHalfLength(), bp.gate(), own, districts, plan);
        }
        Random r = new Random(own);
        return new CityLayout(10 + r.nextInt(3), 10 + r.nextInt(3), bp.gate(), own, districts, plan);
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
