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

    static void conclude(War war, KingdomService kingdoms, ClaimMap claims, CrownLedger ledger) {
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
        if (winner.natural() || loser.natural()) {
            Kingdom natural = winner.natural() ? winner : loser;
            Kingdom players = winner.natural() ? loser : winner;
            ledger.rest(natural.id(), players.id(), CrownWars.PEACE);
            String before = "";
            if (loser.natural()) {
                before = ledger.overlord(loser.id()).filter(o -> !o.equals(winner.id())).flatMap(kingdoms::byId)
                        .map(o -> " instead of " + o.name()).orElse("");
                ledger.submit(loser.id(), winner.id());
            }
            Bukkit.getServer().sendRichMessage("<gold><b>" + winner.name() + "</b> has defeated <b>" + loser.name() + "</b> ("
                    + war.scoreOf(winner.id()) + "-" + war.scoreOf(loser.id()) + ")! <yellow>Spoils: " + s.tribute() + "."
                    + (loser.natural() ? " " + Crowns.ruler(loser) + " kneels, and " + loser.name() + " now pays tribute to "
                    + winner.name() + before + ": " + CrownWars.TRIBUTE + " a day." : ""));
            return;
        }
        Bukkit.getServer().sendRichMessage("<gold><b>" + winner.name() + "</b> has defeated <b>" + loser.name()
                + "</b> (" + war.attackerScore() + "-" + war.defenderScore() + ")! <yellow>Tribute: "
                + s.tribute() + ", land annexed: " + s.annexed().size() + " chunk(s).");
    }
}
