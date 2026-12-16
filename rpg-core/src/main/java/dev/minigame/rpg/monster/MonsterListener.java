package dev.minigame.rpg.monster;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Spider;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import io.papermc.paper.event.player.PlayerNameEntityEvent;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Random;

/**
 * Gives monsters their level as they appear, keeps them out of cities, mixes the plugin's own in with
 * the others at night, and makes those own ones behave: no taming, boats or fighting among themselves.
 */
public final class MonsterListener implements Listener {

    /** The share of monsters appearing above ground that turn out to be bandits or dire wolves. */
    private static final double OWN_SHARE = 0.12;
    private static final int OWN_LIMIT = 8;

    private final Plugin plugin;
    private final Monsters monsters;
    private final Wilds wilds;
    private final Random rng = new Random();

    public MonsterListener(Plugin plugin, Monsters monsters, Wilds wilds) {
        this.plugin = plugin;
        this.monsters = monsters;
        this.wilds = wilds;
    }

    /** Levels the monsters already around. */
    public void adoptAll() {
        for (World w : plugin.getServer().getWorlds()) {
            w.getLivingEntities().forEach(this::adopt);
        }
    }

    private void adopt(Entity e) {
        if (e instanceof Enemy && e instanceof LivingEntity m && !monsters.hasLevel(m)) {
            monsters.adopt(m, wilds.level(m.getLocation()) + rng.nextInt(3) - 1, false);
        }
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity who : e.getEntities()) {
            if (who instanceof LivingEntity living) {
                monsters.cleanse(living);
            }
            adopt(who);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        LivingEntity who = e.getEntity();
        if (!(who instanceof Enemy) || monsters.isOwn(who)) {
            return;
        }
        Location at = e.getLocation();
        SpawnReason why = e.getSpawnReason();
        boolean wild = why == SpawnReason.NATURAL || why == SpawnReason.REINFORCEMENTS || why == SpawnReason.PATROL
                || why == SpawnReason.JOCKEY || why == SpawnReason.MOUNT;
        if (wild && wilds.inCity(at)) {
            e.setCancelled(true);
            return;
        }
        if (why == SpawnReason.NATURAL && (who instanceof Zombie || who instanceof AbstractSkeleton || who instanceof Spider || who instanceof Creeper)
                && at.getWorld().getEnvironment() == World.Environment.NORMAL && at.getBlock().getLightFromSky() >= 12
                && rng.nextDouble() < OWN_SHARE && monsters.count(at, 80) < OWN_LIMIT) {
            e.setCancelled(true);
            plugin.getServer().getScheduler().runTask(plugin, () -> band(at));
            return;
        }
        monsters.adopt(who, wilds.level(at) + rng.nextInt(3) - 1, why == SpawnReason.SPAWNER);
    }

    /** A few bandits, or a pack of wolves where there are woods or snow. */
    private void band(Location at) {
        String biome = at.getBlock().getBiome().getKey().getKey().toLowerCase(Locale.ROOT);
        boolean woods = biome.contains("forest") || biome.contains("taiga") || biome.contains("snow") || biome.contains("grove");
        boolean wolves = rng.nextInt(10) < (woods ? 7 : 2);
        int level = wilds.level(at);
        int size = 2 + rng.nextInt(2);
        for (int i = 0; i < size; i++) {
            Location spot = Places.standing(at.clone().add(rng.nextInt(7) - 3, 0, rng.nextInt(7) - 3));
            if (spot != null) {
                monsters.spawn(wolves ? MonsterKind.DIRE_WOLF : bandit(level), spot, level + rng.nextInt(3) - 1);
            }
        }
    }

    private MonsterKind bandit(int level) {
        int roll = rng.nextInt(10);
        return roll < 1 && level >= 6 ? MonsterKind.BRUTE : roll < 4 ? MonsterKind.BANDIT_ARCHER : MonsterKind.BANDIT;
    }

    /** What a hunt for this monster is called. */
    public static String prey(Monsters monsters, LivingEntity e) {
        return monsters.kind(e).map(MonsterKind::prey).orElseGet(() ->
                e instanceof Zombie ? "zombie" : e instanceof AbstractSkeleton ? "skeleton" : e instanceof Spider ? "spider"
                        : e.getType().getKey().getKey());
    }

    // ------------------------------------------------------------------ bodies

    /** A body feels nothing itself: whatever a player does to it happens to the mob behind it. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBodyHurt(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Mannequin) || !monsters.isBody(e.getEntity())) {
            return;
        }
        e.setCancelled(true);
        // Sweeps and explosions reach the mob by themselves.
        if (!(e instanceof EntityDamageByEntityEvent by) || e.getCause() != DamageCause.ENTITY_ATTACK && e.getCause() != DamageCause.PROJECTILE) {
            return;
        }
        Entity cause = by.getDamageSource().getCausingEntity();
        if (!(cause instanceof Player)) {
            return;
        }
        monsters.struck(e.getEntity()).filter(m -> !m.isDead()).ifPresent(m -> {
            m.damage(e.getDamage(), by.getDamageSource());
            if (by.getDamager() instanceof AbstractArrow arrow && arrow.getPierceLevel() == 0) {
                arrow.remove();
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        // Daylight doesn't burn the plugin's own: they only think like the undead.
        boolean sun = e.getClass() == EntityCombustEvent.class && monsters.isOwn(e.getEntity());
        if (sun || monsters.isBody(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (e.getEntity() instanceof LivingEntity who && monsters.isMonster(who)) {
            monsters.wasHurt(who, e.getFinalDamage());
        }
        if (e instanceof EntityDamageByEntityEvent by && monsters.isOwn(by.getDamager())) {
            monsters.struckAt(by.getDamager());
        }
    }

    /** Says who did it by name and level, not by the label above their head or the mob they're made of. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent e) {
        var source = e.getDamageSource();
        if (e.deathMessage() == null || !(source.getCausingEntity() instanceof LivingEntity by) || !monsters.isMonster(by)) {
            return;
        }
        var last = e.getPlayer().getLastDamageCause();
        String how = source.getDirectEntity() instanceof Projectile ? " was shot by "
                : last != null && last.getCause() == DamageCause.ENTITY_EXPLOSION ? " was blown up by " : " was slain by ";
        e.deathMessage(e.getPlayer().displayName().append(Component.text(how)).append(monsters.name(by)));
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(EntityDeathEvent e) {
        if (monsters.isBody(e.getEntity())) {
            e.getDrops().clear();
            e.setDroppedExp(0);
            return;
        }
        monsters.kind(e.getEntity()).ifPresent(kind -> {
            e.getDrops().clear();
            e.setDroppedExp(e.getEntity().getKiller() == null ? 0 : kind.isBoss() ? 200 : 6);
            if (e.getEntity().getKiller() != null) {
                Loot.from(kind, monsters.level(e.getEntity()), rng).forEach(d -> e.getDrops().add(Gear.item(d)));
            }
        });
    }

    // ------------------------------------------------------------------ manners

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() != null && monsters.isOwn(e.getEntity()) && !(e.getTarget() instanceof Player)) {
            e.setCancelled(true);
        }
    }

    /** Monsters never hurt each other, so a boss can't be beaten by its own archers. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onQuarrel(EntityDamageByEntityEvent e) {
        Entity by = e.getDamager() instanceof Projectile p && p.getShooter() instanceof Entity s ? s : e.getDamager();
        if (monsters.isOwn(by) && monsters.isMonster(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onName(PlayerNameEntityEvent e) {
        monsters.named(e.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTame(EntityTameEvent e) {
        if (monsters.isOwn(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        if (monsters.isOwn(e.getEntity())) {
            e.setCancelled(true);
            return;
        }
        for (Entity now : e.getTransformedEntities()) {
            if (now instanceof LivingEntity who) {
                monsters.cleanse(who);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoard(VehicleEnterEvent e) {
        if (monsters.isOwn(e.getEntered())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTouch(PlayerInteractEntityEvent e) {
        if (monsters.isOwn(e.getRightClicked()) || monsters.isBody(e.getRightClicked())) {
            e.setCancelled(true);
        }
    }
}
