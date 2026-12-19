package dev.minigame.rpg.monster;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stops monster farms from printing money: whoever keeps killing in one small spot earns less and
 * less there. Moving on, or leaving it for ten minutes, brings the full reward back.
 */
public final class Fatigue {

    private static final int REMEMBERED = 60;
    private static final int FREE = 30;
    private static final double NEAR = 10;
    private static final long FADES_MS = 10 * 60_000L;

    private record Kill(long at, double x, double z) {
    }

    private final Map<UUID, Deque<Kill>> kills = new HashMap<>();

    /** Counts a kill; returns the share of the reward it earns. */
    public double record(UUID player, double x, double z, long now) {
        Deque<Kill> recent = kills.computeIfAbsent(player, p -> new ArrayDeque<>());
        while (!recent.isEmpty() && (recent.size() >= REMEMBERED || now - recent.peek().at > FADES_MS)) {
            recent.poll();
        }
        long here = recent.stream().filter(k -> Math.hypot(k.x - x, k.z - z) <= NEAR).count();
        recent.add(new Kill(now, x, z));
        return here < FREE ? 1 : Math.max(0.1, 1 - (here - FREE + 1) * 0.05);
    }

    /** The share a kill here would earn, without counting it. */
    public double peek(UUID player, double x, double z, long now) {
        Deque<Kill> recent = kills.get(player);
        if (recent == null) {
            return 1;
        }
        long here = recent.stream().filter(k -> now - k.at <= FADES_MS && Math.hypot(k.x - x, k.z - z) <= NEAR).count();
        return here < FREE ? 1 : Math.max(0.1, 1 - (here - FREE + 1) * 0.05);
    }

    public void forget(UUID player) {
        kills.remove(player);
    }
}
