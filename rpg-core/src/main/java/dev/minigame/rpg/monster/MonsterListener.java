package dev.minigame.rpg.monster;

import net.kyori.adventure.text.Component;
import org.bukkit.Difficulty;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.PiglinAbstract;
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

import java.util.List;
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
    /** The same where the land has monsters of its own. */
    private static final double NATIVE_SHARE = 0.3;
    /** How often, and how likely, somebody who lives there comes a player's way, day or night. */
    public static final int ROAM_PERIOD = 600;
    private static final double ROAM_ODDS = 0.3;
    private static final int ROAM_LIMIT = 4;

    private final Plugin plugin;
    private final Monsters monsters;
    private final Wilds wilds;
    private final Regions regions;
    private final Random rng = new Random();

    public MonsterListener(Plugin plugin, Monsters monsters, Wilds wilds, Regions regions) {
        this.plugin = plugin;
        this.monsters = monsters;
        this.wilds = wilds;
        this.regions = regions;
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
        if (why == SpawnReason.NATURAL && common(who, at) && rng.nextDouble() < NATIVE_SHARE && monsters.count(at, 80) < OWN_LIMIT) {
            String realm = regions.realm(at.getWorld(), at.getBlockX(), at.getBlockZ());
            boolean natives = Natives.any(realm);
            if (!natives && (at.getWorld().getEnvironment() != World.Environment.NORMAL || rng.nextDouble() >= OWN_SHARE / NATIVE_SHARE)) {
                monsters.adopt(who, wilds.level(at) + rng.nextInt(3) - 1, false);
                return;
            }
            e.setCancelled(true);
            plugin.getServer().getScheduler().runTask(plugin, () -> band(at, realm));
            return;
        }
        monsters.adopt(who, wilds.level(at) + rng.nextInt(3) - 1, why == SpawnReason.SPAWNER);
    }

    /** The sort of monster that others can take the place of: under open sky, or anywhere in the Nether and the End. */
    private static boolean common(LivingEntity who, Location at) {
        return switch (at.getWorld().getEnvironment()) {
            case NORMAL -> (who instanceof Zombie || who instanceof AbstractSkeleton || who instanceof Spider || who instanceof Creeper)
                    && at.getBlock().getLightFromSky() >= 12;
            case NETHER -> who instanceof PigZombie || who instanceof PiglinAbstract || who instanceof AbstractSkeleton || who instanceof MagmaCube;
            case THE_END -> who instanceof Enderman;
            default -> false;
        };
    }

    /** Sends some of those who live there towards players out in the wilds; run every {@link #ROAM_PERIOD} ticks. */
    public void roam() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Location at = p.getLocation();
            World w = at.getWorld();
            if (!Monsters.fair(p) || w.getDifficulty() == Difficulty.PEACEFUL || rng.nextDouble() >= ROAM_ODDS || monsters.count(at, 80) >= ROAM_LIMIT) {
                continue;
            }
            double angle = rng.nextDouble() * Math.PI * 2;
            double far = 32 + rng.nextInt(14);
            int x = (int) Math.floor(at.getX() + Math.cos(angle) * far);
            int z = (int) Math.floor(at.getZ() + Math.sin(angle) * far);
            boolean open = w.getEnvironment() == World.Environment.NORMAL;
            if (!w.isChunkLoaded(x >> 4, z >> 4) || open && at.getBlock().getLightFromSky() < 8) {
                continue;
            }
            Location spot = Places.standing(new Location(w, x, open ? w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1 : at.getY(), z));
            String realm = regions.realm(w, x, z);
            // Whoever is at home in a building already has company there.
            if (spot != null && Natives.any(realm) && wilds.wilderness(spot) && !regions.built(w, x, z, 30)) {
                band(spot, realm);
            }
        }
    }

    /** A few of those who live in this realm. Elsewhere bandits, or a pack of wolves where there are woods or snow. */
    private void band(Location at, String realm) {
        int strength = wilds.level(at);
        List<MonsterKind> natives = Natives.band(realm, strength, rng);
        if (!natives.isEmpty()) {
            for (MonsterKind kind : natives) {
                Location spot = Places.standing(at.clone().add(rng.nextInt(5) - 2, 0, rng.nextInt(5) - 2));
                if (spot != null) {
                    monsters.spawn(kind, spot, strength + rng.nextInt(3) - 1);
                }
            }
            return;
        }
        String biome = at.getBlock().getBiome().getKey().getKey().toLowerCase(Locale.ROOT);
        boolean woods = biome.contains("forest") || biome.contains("taiga") || biome.contains("snow") || biome.contains("grove");
        boolean wolves = rng.nextInt(10) < (woods ? 7 : 2);
        int level = strength;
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

    // ------------------------------------------------------------------ boss trials

    /** A boss's wards break blow by blow, whoever's land they stand on, and nothing else harms them. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onWardHurt(EntityDamageEvent e) {
        if (!monsters.isWard(e.getEntity())) {
            return;
        }
        e.setCancelled(true);
        if (e instanceof EntityDamageByEntityEvent by && by.getDamageSource().getCausingEntity() instanceof Player p && Monsters.fair(p)) {
            monsters.wardStruck(e.getEntity(), p);
            if (by.getDamager() instanceof AbstractArrow arrow) {
                arrow.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWardTouched(org.bukkit.event.player.PlayerArmorStandManipulateEvent e) {
        if (monsters.isWard(e.getRightClicked())) {
            e.setCancelled(true);
        }
    }

    /** A boss behind its wards, or between stages, feels nothing; a staggered one feels more. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBossHurt(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || !monsters.isOwn(mob)) {
            return;
        }
        if (monsters.guarded(mob)) {
            e.setCancelled(true);
            if (e instanceof EntityDamageByEntityEvent by && by.getDamageSource().getCausingEntity() instanceof Player p) {
                monsters.shrugged(mob, p);
            }
            return;
        }
        double frail = monsters.frailty(mob);
        if (frail != 1) {
            e.setDamage(e.getDamage() * frail);
        }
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
        if (e instanceof EntityDamageByEntityEvent by && by.getDamageSource().getCausingEntity() instanceof Player p && monsters.isOwn(e.getEntity())) {
            monsters.struckBy(e.getEntity(), p);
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
