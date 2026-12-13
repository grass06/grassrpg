package dev.minigame.rpg.economy;

/**
 * A mutable coin purse: a single balance held as copper base units, with deposit, withdraw and
 * afford checks. All operations are synchronized so a player's balance stays consistent even if
 * touched from more than one thread (e.g. an async market transaction and the main thread). The
 * balance can never go negative — an over-withdrawal throws and leaves it untouched.
 */
public final class Purse {

    private long copper;

    public Purse() {
        this(Money.ZERO);
    }

    public Purse(Money initial) {
        if (initial.isNegative()) {
            throw new IllegalArgumentException("a purse cannot start with a negative balance: " + initial);
        }
        this.copper = initial.copper();
    }

    public synchronized Money balance() {
        return Money.ofCopper(copper);
    }

    public synchronized boolean canAfford(Money amount) {
        return copper >= amount.copper();
    }

    public synchronized void deposit(Money amount) {
        requireNonNegative(amount);
        copper = Math.addExact(copper, amount.copper());
    }

    public synchronized void withdraw(Money amount) {
        requireNonNegative(amount);
        if (copper < amount.copper()) {
            throw new InsufficientFundsException(Money.ofCopper(copper), amount);
        }
        copper -= amount.copper();
    }

    private static void requireNonNegative(Money amount) {
        if (amount.isNegative()) {
            throw new IllegalArgumentException("amount must not be negative: " + amount);
        }
    }
}
