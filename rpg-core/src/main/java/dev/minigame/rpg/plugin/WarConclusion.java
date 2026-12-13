package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarSpoils;
import org.bukkit.Bukkit;

/** Pays out a decided war (tribute and annexed land) and announces it to the server. */
final class WarConclusion {

    private WarConclusion() {
    }

    static void conclude(War war, KingdomService kingdoms, ClaimMap claims) {
        WarOutcome outcome = war.outcome().orElse(WarOutcome.TRUCE);
        if (outcome == WarOutcome.TRUCE) {
            return;
        }
        boolean attackerWon = outcome == WarOutcome.ATTACKER_VICTORY;
        Kingdom winner = kingdoms.byId(attackerWon ? war.attacker() : war.defender()).orElse(null);
        Kingdom loser = kingdoms.byId(attackerWon ? war.defender() : war.attacker()).orElse(null);
        if (winner == null || loser == null) {
            return; // one side disbanded mid-war; nothing left to take
        }
        WarSpoils.Settlement s = WarSpoils.settle(winner, loser, claims);
        Bukkit.getServer().sendRichMessage("<gold><b>" + winner.name() + "</b> has defeated <b>" + loser.name()
                + "</b> (" + war.attackerScore() + "-" + war.defenderScore() + ")! <yellow>Tribute: "
                + s.tribute() + ", land annexed: " + s.annexed().size() + " chunk(s).");
    }
}
