package dev.minigame.rpg.kingdom;

/**
 * How much land a kingdom may claim for itself with {@code /kingdom claim}. It grows with the kingdom.
 * The land its cities stand on comes on top, and so does what it wins in a war.
 */
public final class ClaimLimit {

    public static final int BASE = 40;
    public static final int PER_MEMBER = 10;
    public static final int PER_CAPITAL_LEVEL = 25;
    /** Members beyond this many bring no more land, or a crowd of idle ones would. */
    public static final int MEMBERS_COUNTED = 20;

    private ClaimLimit() {
    }

    public static int of(Kingdom k) {
        return of(k.memberCount(), k.capital().map(City::level).orElse(0));
    }

    /** @param capitalLevel 0 if there's no capital yet */
    static int of(int members, int capitalLevel) {
        return BASE + PER_MEMBER * Math.min(MEMBERS_COUNTED, members) + PER_CAPITAL_LEVEL * capitalLevel;
    }
}
