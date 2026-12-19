package dev.minigame.rpg.season;

import dev.minigame.rpg.monster.Scaling;

/**
 * The chance a monster drops a festival token. It follows the coins the kill is worth, so a token adds
 * about a fifth to what hunting earns: weak monsters by the city, ones far below the hunter and kills
 * in a farmed-out spot drop few, while tough ones far out drop more.
 */
public final class TokenOdds {

    /** Copper of kill reward per token, on average. A token buys about 50-70c at the stall. */
    static final double COPPER_PER_TOKEN = 300;
    static final double MOST = 0.15;

    private TokenOdds() {
    }

    /**
     * @param worth the share of the reward the kill earns (levels apart, farming in one spot), 0-1
     */
    public static double of(int level, double weight, double worth) {
        return Math.min(MOST, Scaling.coins(level, weight) * Math.max(0, worth) / COPPER_PER_TOKEN);
    }
}
