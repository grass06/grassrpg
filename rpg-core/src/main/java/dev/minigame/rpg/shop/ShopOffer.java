package dev.minigame.rpg.shop;

import dev.minigame.rpg.economy.Money;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a player's shop sign offers: whether it sells from its chest or buys into it, how many items make
 * one lot, and what a lot costs. Written on the sign as {@code [shop]} or {@code [buy]} over a price like
 * {@code 5s}, {@code 16 for 5s} or {@code 1g each}. Every sale pays a {@link #FEE_PERCENT}% market fee
 * out of what the receiving player gets.
 */
public record ShopOffer(Mode mode, int lot, Money price) {

    public enum Mode {
        /** The owner sells what is in the chest. */
        SELL,
        /** The owner buys into the chest, paying from their till. */
        BUY
    }

    public static final int FEE_PERCENT = 5;
    public static final int MAX_LOT = 64;
    /** Far beyond anything worth selling, and nowhere near overflowing a purse. */
    public static final Money MAX_PRICE = Money.of(100, 0, 0, 0);

    private static final Pattern LOT_FIRST = Pattern.compile("^(\\d+)\\s*(?:for|x)\\s*(.+)$");
    private static final Pattern LOT_LAST = Pattern.compile("^(.+?)\\s*(?:for|per|/)\\s*(\\d+)$");

    public ShopOffer {
        if (lot < 1 || lot > MAX_LOT) {
            throw new IllegalArgumentException("A lot is 1 to " + MAX_LOT + " items.");
        }
        if (price.copper() <= 0) {
            throw new IllegalArgumentException("The price has to be at least 1c.");
        }
        if (price.compareTo(MAX_PRICE) > 0) {
            throw new IllegalArgumentException("That price is more than anyone could pay.");
        }
    }

    /** The kind of shop a sign's first line asks for, or null if it isn't a shop sign at all. */
    public static Mode tag(String firstLine) {
        String t = firstLine == null ? "" : firstLine.strip().toLowerCase(Locale.ROOT);
        return switch (t) {
            case "[shop]", "[sell]", "[selling]", "[sale]" -> Mode.SELL;
            case "[buy]", "[buying]" -> Mode.BUY;
            default -> null;
        };
    }

    /**
     * Reads the price from the rest of the sign. Throws with a message fit to show the player when it
     * can't be read.
     */
    public static ShopOffer parse(Mode mode, String text) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        t = t.replaceFirst("\\s*each$", "");
        if (t.isEmpty()) {
            throw new IllegalArgumentException("Write the price under it, like 5s or 16 for 5s.");
        }
        int lot = 1;
        String money = t;
        Matcher first = LOT_FIRST.matcher(t);
        Matcher last = LOT_LAST.matcher(t);
        if (first.matches()) {
            lot = number(first.group(1));
            money = first.group(2);
        } else if (last.matches()) {
            money = last.group(1);
            lot = number(last.group(2));
        }
        Money price;
        try {
            price = Money.parse(money);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IllegalArgumentException("Write the price in coins, like 5s, 1g 20s or 16 for 5s.");
        }
        return new ShopOffer(mode, lot, price);
    }

    private static int number(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE; // too many digits: the constructor turns it away
        }
    }

    /** What {@code lots} lots cost. */
    public Money cost(int lots) {
        return price.times(lots);
    }

    /** The market's cut of a sale worth {@code amount}. */
    public static Money fee(Money amount) {
        return Money.ofCopper(amount.copper() * FEE_PERCENT / 100);
    }

    /** How the price reads on the sign and in menus. */
    public String priceText() {
        return lot == 1 ? price + " each" : lot + " for " + price;
    }
}
