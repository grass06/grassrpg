package dev.minigame.rpg.reputation;

import dev.minigame.rpg.economy.Money;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns trade into reputation: every {@code copperPerPoint} of value a player trades with a faction's
 * merchants earns one point of standing. The remainder carries over per player, so many small trades
 * add up just like one big one. Because every buy/sell round trip costs the player the merchant's
 * spread, goodwill can be "bought", but only by spending real coin.
 */
public final class Goodwill {

    private final long copperPerPoint;
    private final Map<UUID, Long> carry = new ConcurrentHashMap<>();

    public Goodwill(long copperPerPoint) {
        if (copperPerPoint <= 0) {
            throw new IllegalArgumentException("copperPerPoint must be positive");
        }
        this.copperPerPoint = copperPerPoint;
    }

    /** Records {@code value} traded by {@code player}; returns the reputation points it earned. */
    public int record(UUID player, Money value) {
        long total = carry.getOrDefault(player, 0L) + Math.max(0, value.copper());
        int points = (int) Math.min(Integer.MAX_VALUE, total / copperPerPoint);
        carry.put(player, total % copperPerPoint);
        return points;
    }
}
