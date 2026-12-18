package dev.minigame.rpg.shop;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.Purse;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Each shopkeeper's till: one balance shared by all their shops, so sales pile up while they're away
 * and buying shops have something to pay with. The owner moves coins between till and purse by command.
 */
public final class Tills {

    private final Map<UUID, Purse> tills = new ConcurrentHashMap<>();

    public Purse of(UUID owner) {
        return tills.computeIfAbsent(owner, id -> new Purse());
    }

    public Money balance(UUID owner) {
        Purse till = tills.get(owner);
        return till == null ? Money.ZERO : till.balance();
    }

    /** Every till that holds anything, for saving. */
    public Map<UUID, Long> snapshot() {
        Map<UUID, Long> out = new HashMap<>();
        tills.forEach((owner, till) -> {
            long copper = till.balance().copper();
            if (copper > 0) {
                out.put(owner, copper);
            }
        });
        return out;
    }

    public void restore(Map<UUID, Long> saved) {
        tills.clear();
        saved.forEach((owner, copper) -> of(owner).deposit(Money.ofCopper(copper)));
    }
}
