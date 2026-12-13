package dev.minigame.rpg.economy;

/** Thrown when a withdrawal asks for more than a purse holds. Carries both amounts for messaging. */
public final class InsufficientFundsException extends RuntimeException {

    private final transient Money available;
    private final transient Money requested;

    public InsufficientFundsException(Money available, Money requested) {
        super("tried to withdraw " + requested + " from a balance of " + available);
        this.available = available;
        this.requested = requested;
    }

    public Money available() {
        return available;
    }

    public Money requested() {
        return requested;
    }
}
