package dev.minigame.rpg.economy;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable, exact amount of money, counted internally as a single {@code long} of copper base
 * units. No floating point is ever involved, and every arithmetic operation is overflow-checked, so
 * balances can never silently drift. 1 platinum = 1,000,000 copper, which leaves room for roughly
 * nine trillion platinum before overflow — far more than any economy needs.
 */
public final class Money implements Comparable<Money> {

    public static final Money ZERO = new Money(0L);

    private static final Pattern TOKEN = Pattern.compile("(\\d+)\\s*(pt|p|g|s|c)", Pattern.CASE_INSENSITIVE);

    private final long copper;

    private Money(long copper) {
        this.copper = copper;
    }

    public static Money ofCopper(long copper) {
        return copper == 0L ? ZERO : new Money(copper);
    }

    /** Builds an amount from a coin count of each denomination; any may be zero. */
    public static Money of(long platinum, long gold, long silver, long copper) {
        long total = copper;
        total = Math.addExact(total, Math.multiplyExact(silver, Denomination.SILVER.inCopper()));
        total = Math.addExact(total, Math.multiplyExact(gold, Denomination.GOLD.inCopper()));
        total = Math.addExact(total, Math.multiplyExact(platinum, Denomination.PLATINUM.inCopper()));
        return ofCopper(total);
    }

    public long copper() {
        return copper;
    }

    public boolean isZero() {
        return copper == 0L;
    }

    public boolean isNegative() {
        return copper < 0L;
    }

    public Money plus(Money other) {
        return ofCopper(Math.addExact(copper, other.copper));
    }

    public Money minus(Money other) {
        return ofCopper(Math.subtractExact(copper, other.copper));
    }

    public Money times(long factor) {
        return ofCopper(Math.multiplyExact(copper, factor));
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(copper, other.copper);
    }

    /**
     * Splits the amount greedily into coins, most valuable first, omitting any denomination with a
     * zero count. The sign is dropped here (see {@link #toString()} for signed display).
     */
    public Map<Denomination, Long> breakdown() {
        Map<Denomination, Long> out = new LinkedHashMap<>();
        long remaining = Math.abs(copper);
        for (Denomination d : Denomination.highToLow()) {
            long count = remaining / d.inCopper();
            if (count > 0) {
                out.put(d, count);
                remaining -= count * d.inCopper();
            }
        }
        return out;
    }

    @Override
    public String toString() {
        if (copper == 0L) {
            return "0" + Denomination.COPPER.symbol();
        }
        StringBuilder sb = new StringBuilder();
        if (copper < 0L) {
            sb.append('-');
        }
        boolean first = true;
        for (Map.Entry<Denomination, Long> e : breakdown().entrySet()) {
            if (!first) {
                sb.append(' ');
            }
            sb.append(e.getValue()).append(e.getKey().symbol());
            first = false;
        }
        return sb.toString();
    }

    /**
     * Parses a string like "1pt 2g 3s 4c", "1g20s", or "5C". Whitespace is optional, case is
     * ignored, and "p" is accepted as a synonym for "pt". Throws {@link IllegalArgumentException}
     * if the string is empty or contains anything that is not a recognised coin token.
     */
    public static Money parse(String input) {
        if (input == null) {
            throw new IllegalArgumentException("money string is null");
        }
        // Work on a whitespace-free copy so the "every character was consumed" check below is exact.
        String compact = input.replaceAll("\\s+", "");
        if (compact.isEmpty()) {
            throw new IllegalArgumentException("empty money string");
        }
        Matcher m = TOKEN.matcher(compact);
        long total = 0L;
        int matchedChars = 0;
        while (m.find()) {
            long count = Long.parseLong(m.group(1));
            long unit = switch (m.group(2).toLowerCase(Locale.ROOT)) {
                case "pt", "p" -> Denomination.PLATINUM.inCopper();
                case "g" -> Denomination.GOLD.inCopper();
                case "s" -> Denomination.SILVER.inCopper();
                case "c" -> Denomination.COPPER.inCopper();
                default -> throw new IllegalArgumentException("unknown coin: " + m.group(2));
            };
            total = Math.addExact(total, Math.multiplyExact(count, unit));
            matchedChars += m.group().length();
        }
        // Reject leftover garbage: every character must have been part of a recognised token.
        if (matchedChars != compact.length()) {
            throw new IllegalArgumentException("not a money amount: " + input);
        }
        return ofCopper(total);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money other && other.copper == copper;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(copper);
    }
}
