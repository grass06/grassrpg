package dev.minigame.rpg.reputation;

import dev.minigame.rpg.economy.TradeTerms;

import java.util.Optional;

/**
 * How a faction's merchants treat a customer, by their standing with the faction. Friends get a
 * discount when buying and a better price when selling. The hostile pay a premium and get lowballed,
 * and the hated are turned away. Every tier keeps selling below buying (see {@link TradeTerms}), so
 * even a revered customer can't turn a profit by round-tripping goods.
 */
public final class MerchantTerms {

    private MerchantTerms() {
    }

    /** The deal for {@code tier}, or empty if merchants refuse to trade at all. */
    public static Optional<TradeTerms> forTier(ReputationTier tier) {
        return switch (tier) {
            case HATED -> Optional.empty();
            case HOSTILE -> Optional.of(new TradeTerms(125, 65));
            case NEUTRAL -> Optional.of(TradeTerms.STANDARD);
            case LIKED -> Optional.of(new TradeTerms(96, 82));
            case TRUSTED -> Optional.of(new TradeTerms(93, 84));
            case REVERED -> Optional.of(new TradeTerms(90, 86));
        };
    }
}
