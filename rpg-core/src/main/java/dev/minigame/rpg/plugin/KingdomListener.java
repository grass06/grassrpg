package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.ClaimRules;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.WarService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Optional;
import java.util.UUID;

/**
 * Enforces kingdom land and scores wars. Outsiders can't build, break, use buckets or open containers
 * on claimed land ({@link ClaimRules}), except an enemy kingdom during an ACTIVE war, which can lay
 * siege. Explosions only damage claimed land when a player who could build there lit them. Killing a
 * member of a kingdom you're actively at war with scores for your side, and a decided war pays out
 * via {@link WarConclusion}. Admins ({@code rpg.admin}) bypass land protection.
 */
final class KingdomListener implements Listener {

    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final WarService wars;

    KingdomListener(KingdomService kingdoms, ClaimMap claims, WarService wars) {
        this.kingdoms = kingdoms;
        this.claims = claims;
        this.wars = wars;
    }

    private boolean allowed(Player player, Location where) {
        if (player.hasPermission("rpg.admin")) {
            return true;
        }
        return ClaimRules.canModify(ownerOf(where), kingdomIdOf(player.getUniqueId()), wars);
    }

    private Optional<UUID> ownerOf(Location where) {
        return claims.owner(new ChunkPos(where.getWorld().getName(), where.getBlockX() >> 4, where.getBlockZ() >> 4));
    }

    private Optional<UUID> kingdomIdOf(UUID player) {
        return kingdoms.kingdomOf(player).map(Kingdom::id);
    }

    private void deny(Player player, Location where) {
        String owner = ownerOf(where).flatMap(kingdoms::byId).map(Kingdom::name).orElse("another kingdom");
        player.sendActionBar(Component.text("This land belongs to " + owner + ".", NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onOpenContainer(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || !(block.getState(false) instanceof Container)) {
            return;
        }
        if (!allowed(e.getPlayer(), block.getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), block.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        Player igniter = null;
        Entity source = e.getEntity() instanceof TNTPrimed tnt ? tnt.getSource() : null;
        if (source instanceof Player p) {
            igniter = p;
        }
        final Player who = igniter;
        e.blockList().removeIf(b -> ownerOf(b.getLocation()).isPresent()
                && (who == null || !allowed(who, b.getLocation())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }
        Optional<Kingdom> killerKingdom = kingdoms.kingdomOf(killer.getUniqueId());
        Optional<Kingdom> victimKingdom = kingdoms.kingdomOf(victim.getUniqueId());
        if (killerKingdom.isEmpty() || victimKingdom.isEmpty()) {
            return;
        }
        boolean founder = victimKingdom.get().founder().equals(victim.getUniqueId());
        wars.recordKill(killerKingdom.get().id(), victimKingdom.get().id(), founder).ifPresent(r -> {
            String line = "<red>⚔ " + killer.getName() + " (" + killerKingdom.get().name() + ") slew "
                    + victim.getName() + (founder ? ", their founder" : "") + " <gray>(+" + r.points()
                    + ") <white>" + r.war().attackerScore() + " - " + r.war().defenderScore()
                    + " <gray>(first to " + WarService.SCORE_TO_WIN + ")";
            notifyMembers(killerKingdom.get(), line);
            notifyMembers(victimKingdom.get(), line);
            if (r.decided()) {
                WarConclusion.conclude(r.war(), kingdoms, claims);
            }
        });
    }

    private static void notifyMembers(Kingdom k, String message) {
        for (UUID member : k.members().keySet()) {
            Player p = org.bukkit.Bukkit.getPlayer(member);
            if (p != null) {
                p.sendRichMessage(message);
            }
        }
    }
}
