package dev.minigame.rpg.monster;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.Random;

/** What some monsters' blows do besides hurting, and the magic that those with a staff throw. */
public final class Stings implements Listener {

    private static final double ODDS = 0.4;
    private static final double BOLT_SPEED = 0.9;
    private static final int BOLT_TICKS = 40;

    private final Plugin plugin;
    private final Monsters monsters;
    private final NamespacedKey boltKey;
    private final Random rng = new Random();

    public Stings(Plugin plugin, Monsters monsters) {
        this.plugin = plugin;
        this.monsters = monsters;
        this.boltKey = new NamespacedKey(plugin, "bolt");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlow(EntityDamageByEntityEvent e) {
        Entity by = e.getDamager() instanceof Projectile p && p.getShooter() instanceof Entity s ? s : e.getDamager();
        if (e.getEntity() instanceof Player p && e.getFinalDamage() > 0) {
            monsters.kind(by).filter(k -> k.sting() != null && (k.caster() || rng.nextDouble() < ODDS)).ifPresent(k -> sting(p, k.sting(), plugin));
        }
    }

    static void sting(Player p, MonsterKind.Sting how, Plugin plugin) {
        switch (how) {
            case FIRE -> p.setFireTicks(Math.max(p.getFireTicks(), 60));
            case SLOW -> p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
            case POISON -> p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 70, 0));
            case WEAK -> p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
            case DARK -> p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 90, 0));
            // After the blow has pushed them back, or that would be all they feel.
            case TOSS -> plugin.getServer().getScheduler().runTask(plugin, () -> p.setVelocity(p.getVelocity().setY(0.75)));
        }
    }

    /** Whoever has a staff throws a bolt of magic where a skeleton would have shot an arrow. */
    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        MonsterKind kind = monsters.kind(e.getEntity()).orElse(null);
        if (kind == null || !kind.caster() || !(e.getEntity() instanceof Mob mob)) {
            return;
        }
        e.setCancelled(true);
        monsters.struckAt(mob);
        Location from = mob.getEyeLocation();
        Vector way = mob.getTarget() == null ? from.getDirection()
                : mob.getTarget().getEyeLocation().subtract(0, 0.4, 0).subtract(from).toVector();
        if (way.lengthSquared() < 0.01) {
            return;
        }
        boolean fire = kind.sting() == MonsterKind.Sting.FIRE;
        Snowball bolt = mob.launchProjectile(Snowball.class, way.normalize().multiply(BOLT_SPEED));
        bolt.setItem(new ItemStack(fire ? Material.FIRE_CHARGE : Material.SLIME_BALL));
        bolt.setGravity(false);
        bolt.setPersistent(false);
        bolt.getPersistentDataContainer().set(boltKey, PersistentDataType.BOOLEAN, true);
        from.getWorld().playSound(from, fire ? Sound.ENTITY_BLAZE_SHOOT : Sound.ENTITY_WITCH_THROW, 0.8f, 0.9f);
        new BukkitRunnable() {
            private int age;

            @Override
            public void run() {
                if (!bolt.isValid() || age++ > BOLT_TICKS) {
                    bolt.remove();
                    cancel();
                    return;
                }
                bolt.getWorld().spawnParticle(fire ? Particle.FLAME : Particle.ITEM_SLIME, bolt.getLocation(), 2, 0.05, 0.05, 0.05, 0.01);
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoltHit(ProjectileHitEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(boltKey)) {
            return;
        }
        if (e.getHitEntity() != null) {
            e.setCancelled(true);
            if (!(e.getHitEntity() instanceof Player p) || !(e.getEntity().getShooter() instanceof Mob mob) || !mob.isValid()) {
                return; // it flies on, past its friends
            }
            monsters.kind(mob).ifPresent(k -> p.damage(k.damage(), mob));
        }
        e.getEntity().remove();
    }
}
