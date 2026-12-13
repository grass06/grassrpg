package dev.minigame.rpg.kingdom;

import java.util.Optional;
import java.util.UUID;

/**
 * Who may change a kingdom's land. In peacetime only its members can build, break or open containers
 * there. An ACTIVE war opens the land to the enemy kingdom, so a siege can breach the walls. Unclaimed
 * land is open to everyone.
 */
public final class ClaimRules {

    private ClaimRules() {
    }

    /**
     * @param chunkOwner   the kingdom that owns the chunk, if any
     * @param actorKingdom the kingdom of the player acting, if any
     */
    public static boolean canModify(Optional<UUID> chunkOwner, Optional<UUID> actorKingdom, WarService wars) {
        if (chunkOwner.isEmpty()) {
            return true;
        }
        if (actorKingdom.isEmpty()) {
            return false;
        }
        UUID owner = chunkOwner.get();
        UUID actor = actorKingdom.get();
        if (owner.equals(actor)) {
            return true;
        }
        return wars.ongoingWarBetween(owner, actor).filter(w -> w.state() == WarState.ACTIVE).isPresent();
    }
}
