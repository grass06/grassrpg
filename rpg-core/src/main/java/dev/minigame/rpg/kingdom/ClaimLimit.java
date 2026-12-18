package dev.minigame.rpg.kingdom;

/**
 * How much land a kingdom may claim for itself with {@code /kingdom claim}. It grows with the kingdom,
 * and a kingdom can buy more from its treasury, each chunk dearer than the last, so there is always
 * something worth saving for. The land its cities stand on comes on top, and so does what it wins in a war.
 */
public final class ClaimLimit {

    public static final int BASE = 40;
    public static final int PER_MEMBER = 10;
    public static final int PER_CAPITAL_LEVEL = 25;
    /** Members beyond this many bring no more land, or a crowd of idle ones would. */
    public static final int MEMBERS_COUNTED = 20;

    private ClaimLimit() {
    }

    /** What the first chunk bought costs, in copper; each one after costs {@link #PRICE_STEP} more. */
    public static final long FIRST_PRICE = 10 * 100;
    public static final long PRICE_STEP = 100;
    /** Most chunks bought at once, so a typo can't empty a treasury. */
    public static final int MAX_AT_ONCE = 100;

    public static int of(Kingdom k) {
        return of(k.memberCount(), k.capital().map(City::level).orElse(0)) + k.boughtLand();
    }

    /** Copper for {@code count} more chunks when {@code bought} have been bought already. */
    public static long price(int bought, int count) {
        if (bought < 0 || count < 0) {
            throw new IllegalArgumentException("negative land");
        }
        // count chunks at FIRST_PRICE, plus PRICE_STEP for each of bought, bought+1, ... bought+count-1
        return count * FIRST_PRICE + PRICE_STEP * ((long) count * bought + (long) count * (count - 1) / 2);
    }

    /** @param capitalLevel 0 if there's no capital yet */
    static int of(int members, int capitalLevel) {
        return BASE + PER_MEMBER * Math.min(MEMBERS_COUNTED, members) + PER_CAPITAL_LEVEL * capitalLevel;
    }
}
