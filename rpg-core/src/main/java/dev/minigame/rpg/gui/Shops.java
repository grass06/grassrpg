package dev.minigame.rpg.gui;

import dev.minigame.rpg.economy.Market;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.TradeService;
import dev.minigame.rpg.economy.TradeTerms;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.reputation.Goodwill;
import dev.minigame.rpg.reputation.MerchantTerms;
import dev.minigame.rpg.reputation.ReputationService;
import dev.minigame.rpg.reputation.ReputationTier;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Optional;

/**
 * Opens market screens and ties trade to standing: a faction's merchants price by the player's
 * reputation with that faction ({@link MerchantTerms}), and every coin traded earns a little goodwill
 * back ({@link Goodwill}). One instance is shared by merchant NPCs and the admin {@code /rpg shop}.
 */
public final class Shops {

    /** Copper of trade per point of reputation: ~1.25 gold of commerce to go from Neutral to Liked. */
    public static final long COPPER_PER_GOODWILL = 50;

    private final Market market;
    private final ReputationService reputation;
    private final Goodwill goodwill = new Goodwill(COPPER_PER_GOODWILL);
    private final String factionId;

    public Shops(Market market, ReputationService reputation, String factionId) {
        this.market = market;
        this.reputation = reputation;
        this.factionId = factionId;
    }

    /** Opens the market for {@code player}, unless the faction's merchants refuse to deal with them. */
    public void open(Player player, PlayerProfile profile, String shopName) {
        if (terms(player).isEmpty()) {
            player.sendRichMessage("<red>The merchant turns away: <gray>\"I don't trade with your kind.\"");
            return;
        }
        new ShopMenu(profile, market, shopName, this).open(player);
    }

    /** What a merchant pays a stranger for one {@code itemId} in good condition; empty if unknown. */
    public Optional<Money> worth(String itemId) {
        return market.has(itemId) ? Optional.of(TradeService.quoteSell(market, itemId, 1)) : Optional.empty();
    }

    Optional<TradeTerms> terms(Player player) {
        return MerchantTerms.forTier(tier(player));
    }

    ReputationTier tier(Player player) {
        return reputation.tier(player.getUniqueId(), factionId);
    }

    /** Credits goodwill for a completed trade and announces a change of standing. */
    void recordTrade(Player player, Money value) {
        int points = goodwill.record(player.getUniqueId(), value);
        if (points <= 0) {
            return;
        }
        ReputationTier before = tier(player);
        reputation.adjust(player.getUniqueId(), factionId, points);
        ReputationTier after = tier(player);
        if (after != before) {
            player.sendRichMessage("<gold>The merchants now regard you as <yellow>" + pretty(after)
                    + "<gold>. Your prices have improved.");
        }
    }

    static String pretty(ReputationTier tier) {
        String s = tier.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
