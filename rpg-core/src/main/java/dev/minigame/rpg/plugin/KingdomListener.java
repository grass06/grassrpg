package dev.minigame.rpg.plugin;

import dev.minigame.rpg.guild.GuildService;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.ClaimRules;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.kingdom.WarState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.BlockInventoryHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enforces kingdom land and scores wars. Outsiders can't build, break, use buckets or open containers
 * on claimed land, nor send lava, pistons or fire into it ({@link ClaimRules}), except an enemy kingdom during an ACTIVE war, which can lay
 * siege. Explosions only damage claimed land when a player who could build there lit them. Killing a
 * member of a kingdom you're actively at war with scores for your side, and a decided war pays out
 * via {@link WarConclusion}. The land around spawn is nobody's: it stays as it is and nobody fights there.
 * Guild mates can't hurt each other either, unless their kingdoms are at war. Admins ({@code rpg.admin}) bypass land protection.
 */
final class KingdomListener implements Listener {

    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final WarService wars;
    private final SpawnZone spawn;
    private final GuildService guilds;
    private final CrownLedger ledger;
    private final java.util.function.Predicate<Block> shop;

    KingdomListener(KingdomService kingdoms, ClaimMap claims, WarService wars, SpawnZone spawn, GuildService guilds, CrownLedger ledger,
                    java.util.function.Predicate<Block> shop) {
        this.shop = shop;
        this.ledger = ledger;
        this.spawn = spawn;
        this.guilds = guilds;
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
        ChunkPos chunk = new ChunkPos(where.getWorld().getName(), where.getBlockX() >> 4, where.getBlockZ() >> 4);
        return spawn.guards(chunk) ? Optional.of(SpawnZone.NOBODY) : claims.owner(chunk);
    }

    private Optional<UUID> kingdomIdOf(UUID player) {
        return kingdoms.kingdomOf(player).map(Kingdom::id);
    }

    private void deny(Player player, Location where) {
        UUID owner = ownerOf(where).orElse(null);
        player.sendActionBar(Component.text(SpawnZone.NOBODY.equals(owner) ? "Spawn is protected. Walk a little further out."
                : "This land belongs to " + kingdoms.byId(owner).map(Kingdom::name).orElse("another kingdom") + ".", NamedTextColor.RED));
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

    /** True for blocks a click can take something from, put something in, or write on. */
    private static boolean holdsThings(Block block) {
        Material m = block.getType();
        return Tag.FLOWER_POTS.isTagged(m) || Tag.CAMPFIRES.isTagged(m) || Tag.CAULDRONS.isTagged(m)
                || Tag.BEEHIVES.isTagged(m) || Tag.ALL_SIGNS.isTagged(m) || Tag.CANDLE_CAKES.isTagged(m)
                || m == Material.COMPOSTER || m == Material.CAKE || m == Material.RESPAWN_ANCHOR
                || block.getState(false) instanceof BlockInventoryHolder;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onOpenContainer(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || !holdsThings(block) || shop.test(block)) {
            return; // a player's shop deals with its own visitors
        }
        if (!allowed(e.getPlayer(), block.getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), block.getLocation());
        }
    }

    /** Boats, carts, armour stands and end crystals stay off land you couldn't build on. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlaceEntity(org.bukkit.event.entity.EntityPlaceEvent e) {
        Player p = e.getPlayer();
        if (p != null && !allowed(p, e.getEntity().getLocation())) {
            e.setCancelled(true);
            deny(p, e.getEntity().getLocation());
        }
    }

    /** And so do carriages, which nobody but their owner could take away again. */
    @EventHandler(priority = EventPriority.LOW)
    public void onPlaceCarriage(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || block == null
                || dev.minigame.rpg.carriage.CarriageItem.in(e.getItem()) == null) {
            return;
        }
        Location at = block.getRelative(e.getBlockFace()).getLocation();
        if (!allowed(e.getPlayer(), at)) {
            e.setCancelled(true);
            deny(e.getPlayer(), at);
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

    /** Beds and respawn anchors that blow up; nobody can tell whose they were, so they spare claimed land. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> ownerOf(b.getLocation()).isPresent());
    }

    /**
     * Endermen don't carry kingdoms off, nor do zombies break down their doors; and outsiders don't strip
     * its logs, till its lawns or trample its fields, which isn't breaking or placing blocks either.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent e) {
        Location where = e.getBlock().getLocation();
        Player who = culprit(e.getEntity());
        if (who != null ? !allowed(who, where) : e.getEntity() instanceof Enemy && ownerOf(where).isPresent()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPick(PlayerHarvestBlockEvent e) {
        if (!allowed(e.getPlayer(), e.getHarvestedBlock().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getHarvestedBlock().getLocation());
        }
    }

    // What's set going outside a kingdom mustn't reach into it: lava, pistons, dispensers, fire, trees.

    /** True if something standing at {@code from} may change the block at {@code to}. */
    private boolean reaches(Block from, Block to) {
        if (from.getX() >> 4 == to.getX() >> 4 && from.getZ() >> 4 == to.getZ() >> 4) {
            return true; // the same chunk, as nearly always
        }
        Optional<UUID> owner = ownerOf(to.getLocation());
        return owner.isEmpty() || ClaimRules.canModify(owner, ownerOf(from.getLocation()), wars);
    }

    /** Spawn and the old kingdoms: nobody lives there who could put out a fire, or who'd build with pistons. */
    private boolean kept(Block b) {
        return ownerOf(b.getLocation()).filter(o -> SpawnZone.NOBODY.equals(o) || Kingdom.isNatural(o)).isPresent();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (!reaches(e.getBlock(), e.getToBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent e) {
        if (!reaches(e.getBlock(), e.getBlock().getRelative(e.getDirection())) || !moves(e.getBlock(), e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent e) {
        if (!moves(e.getBlock(), e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    private boolean moves(Block piston, List<Block> blocks, BlockFace way) {
        return !kept(piston) && blocks.stream().allMatch(b -> reaches(piston, b) && reaches(piston, b.getRelative(way))
                && !kept(b) && !kept(b.getRelative(way)));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (e.getBlock().getBlockData() instanceof Directional d) {
            Block target = e.getBlock().getRelative(d.getFacing());
            if (kept(target) || !reaches(e.getBlock(), target)) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        Player who = e.getPlayer() != null ? e.getPlayer() : culprit(e.getIgnitingEntity());
        if (who != null ? !allowed(who, e.getBlock().getLocation())
                : kept(e.getBlock()) || e.getIgnitingBlock() != null && !reaches(e.getIgnitingBlock(), e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (kept(e.getBlock()) || e.getIgnitingBlock() != null && !reaches(e.getIgnitingBlock(), e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGrow(StructureGrowEvent e) {
        Block root = e.getLocation().getBlock();
        e.getBlocks().removeIf(b -> !reaches(root, b.getBlock()));
    }

    // Item frames, paintings and armour stands are entities, so breaking and placing blocks doesn't cover them.

    private static boolean furnishing(Entity e) {
        return e instanceof Hanging || e instanceof ArmorStand;
    }

    /** The player behind an attack, if there is one. */
    private static Player culprit(Entity attacker) {
        return switch (attacker) {
            case Player p -> p;
            case Projectile shot when shot.getShooter() instanceof Player p -> p;
            case TNTPrimed tnt when tnt.getSource() instanceof Player p -> p;
            case AreaEffectCloud cloud when cloud.getSource() instanceof Player p -> p;
            case null, default -> null;
        };
    }

    private boolean spared(Entity furnishing, Entity attacker) {
        if (!furnishing(furnishing) || ownerOf(furnishing.getLocation()).isEmpty()) {
            return false;
        }
        Player who = culprit(attacker);
        if (who != null && allowed(who, furnishing.getLocation())) {
            return false;
        }
        if (who != null) {
            deny(who, furnishing.getLocation());
        }
        return true;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHurtFurnishing(EntityDamageEvent e) {
        Entity by = e instanceof EntityDamageByEntityEvent hit ? hit.getDamager() : null;
        DamageType how = e.getDamageSource().getDamageType(); // the cause isn't always given for explosions
        boolean blast = how == DamageType.EXPLOSION || how == DamageType.PLAYER_EXPLOSION || how == DamageType.BAD_RESPAWN_POINT;
        if ((by != null || blast) && spared(e.getEntity(), by)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreakHanging(HangingBreakEvent e) {
        Entity by = e instanceof HangingBreakByEntityEvent hit ? hit.getRemover() : null;
        if ((by != null || e.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION) && spared(e.getEntity(), by)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlaceHanging(HangingPlaceEvent e) {
        if (e.getPlayer() != null && !allowed(e.getPlayer(), e.getEntity().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getEntity().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUseHanging(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Hanging && !allowed(e.getPlayer(), e.getRightClicked().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getRightClicked().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDressStand(PlayerArmorStandManipulateEvent e) {
        if (!allowed(e.getPlayer(), e.getRightClicked().getLocation())) {
            e.setCancelled(true);
            deny(e.getPlayer(), e.getRightClicked().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent e) {
        Player attacker = culprit(e.getDamager());
        if (!(e.getEntity() instanceof Player victim) || attacker == null || attacker.equals(victim)) {
            return;
        }
        if (peaceful(attacker) || peaceful(victim)) {
            e.setCancelled(true);
            attacker.sendActionBar(Component.text("No fighting at spawn.", NamedTextColor.RED));
        } else if (guilds.together(attacker.getUniqueId(), victim.getUniqueId()) && !atWar(attacker, victim)) {
            e.setCancelled(true);
            attacker.sendActionBar(Component.text(victim.getName() + " is in your guild.", NamedTextColor.RED));
        }
    }

    private boolean peaceful(Player p) {
        return ownerOf(p.getLocation()).filter(SpawnZone.NOBODY::equals).isPresent();
    }

    private boolean atWar(Player a, Player b) {
        Optional<UUID> one = kingdomIdOf(a.getUniqueId());
        Optional<UUID> other = kingdomIdOf(b.getUniqueId());
        return one.isPresent() && other.isPresent() && !one.equals(other)
                && wars.ongoingWarBetween(one.get(), other.get()).filter(w -> w.state() == WarState.ACTIVE).isPresent();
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
                WarConclusion.conclude(r.war(), kingdoms, claims, ledger);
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
