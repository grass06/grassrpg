package dev.minigame.rpg.plugin;

import dev.minigame.rpg.npc.NpcManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/** Keeps NPCs alive: being invulnerable doesn't protect them from players in creative mode. */
final class NpcGuardian implements Listener {

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (e.getEntity().getScoreboardTags().contains(NpcManager.NPC_TAG)
                && e.getCause() != DamageCause.KILL && e.getCause() != DamageCause.VOID) {
            e.setCancelled(true);
        }
    }
}
