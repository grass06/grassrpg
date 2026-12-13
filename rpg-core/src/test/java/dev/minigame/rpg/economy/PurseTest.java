package dev.minigame.rpg.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PurseTest {

    @Test
    void startsEmptyByDefault() {
        assertEquals(Money.ZERO, new Purse().balance());
    }

    @Test
    void startsWithAnInitialBalance() {
        assertEquals(Money.of(0, 1, 0, 0), new Purse(Money.of(0, 1, 0, 0)).balance());
    }

    @Test
    void depositAddsFunds() {
        Purse p = new Purse();
        p.deposit(Money.ofCopper(50));
        p.deposit(Money.ofCopper(25));
        assertEquals(Money.ofCopper(75), p.balance());
    }

    @Test
    void withdrawRemovesFundsWhenAffordable() {
        Purse p = new Purse(Money.ofCopper(100));
        p.withdraw(Money.ofCopper(30));
        assertEquals(Money.ofCopper(70), p.balance());
    }

    @Test
    void canAffordReflectsBalance() {
        Purse p = new Purse(Money.ofCopper(100));
        assertTrue(p.canAfford(Money.ofCopper(100)));
        assertFalse(p.canAfford(Money.ofCopper(101)));
    }

    @Test
    void withdrawingTooMuchThrowsAndLeavesBalanceUntouched() {
        Purse p = new Purse(Money.ofCopper(100));
        InsufficientFundsException ex =
                assertThrows(InsufficientFundsException.class, () -> p.withdraw(Money.ofCopper(150)));
        assertEquals(Money.ofCopper(100), p.balance(), "balance must not change on a failed withdraw");
        assertEquals(Money.ofCopper(100), ex.available());
        assertEquals(Money.ofCopper(150), ex.requested());
    }

    @Test
    void negativeAmountsAreRejected() {
        Purse p = new Purse();
        assertThrows(IllegalArgumentException.class, () -> p.deposit(Money.ofCopper(-1)));
        assertThrows(IllegalArgumentException.class, () -> p.withdraw(Money.ofCopper(-1)));
        assertThrows(IllegalArgumentException.class, () -> new Purse(Money.ofCopper(-1)));
    }
}
