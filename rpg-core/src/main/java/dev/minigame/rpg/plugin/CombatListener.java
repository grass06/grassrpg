package dev.minigame.rpg.plugin;

import dev.minigame.rpg.combat.CombatClass;
import dev.minigame.rpg.combat.CombatStyle;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.monster.Fatigue;
import dev.minigame.rpg.monster.Gear;
import dev.minigame.rpg.monster.Lairs;
import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.MonsterListener;
import dev.minigame.rpg.monster.Monsters;
import dev.minigame.rpg.monster.Scaling;
import dev.minigame.rpg.quest.Quest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fighting monsters, the RPG way: skill and combat job decide how hard players hit, the monster's
 * level how hard it hits back, and every kill pays combat XP and coins, shared between those who did
 * the work. Also the jobs' abilities (sneak + swap hands) and the mage's bolts.
 */
final class CombatListener implements Listener {

    /** How many times a plain monster's reward a boss gives, for its health. */
    private static final int BOSS_COINS = 5;
    private static final int BOSS_XP = 3;

    private static final double BOLT_RANGE = 22;
    private static final int BOLT_TICKS = 12;

    /** Who hurt a monster, how much, and how they last did. */
    private static final class Fight {
        final Map<UUID, Double> damage = new HashMap<>();
        final Map<UUID, CombatStyle> style = new HashMap<>();
        long last;
    }

    private final Monsters monsters;
    private final Lairs lairs;
    private final QuestDesk quests;
    private final Fighter fighters;
    private final Fatigue fatigue = new Fatigue();
    private final Map<UUID, Fight> fights = new HashMap<>();
    private final Map<UUID, Long> ready = new HashMap<>();
    /** How the blow being dealt right now was cast, if it isn't a plain one. */
    private CombatStyle casting;

    CombatListener(Monsters monsters, Lairs lairs, QuestDesk quests, Fighter fighters) {
        this.monsters = monsters;
        this.lairs = lairs;
        this.quests = quests;
        this.fighters = fighters;
    }

    // ------------------------------------------------------------------ blows

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlow(EntityDamageByEntityEvent e) {
        Entity by = e.getDamager() instanceof Projectile p && p.getShooter() instanceof Entity s ? s : e.getDamager();
        if (e.getEntity() instanceof Mob mob && monsters.isMonster(mob)) {
            if (by instanceof Player player && player != e.getEntity()) {
                playerStrikes(e, player, mob);
            }
        } else if (monsters.isMonster(by)) {
            boolean explosion = e.getCause() == DamageCause.ENTITY_EXPLOSION;
            double m = monsters.damage(by, explosion);
            if (e.getEntity() instanceof Player player) {
                CombatClass job = fighters.job(player);
                m *= CombatClass.harmTaken(job, job == null ? 1 : fighters.level(player, job.job().skillId()));
            }
            e.setDamage(e.getDamage() * m);
        }
    }

    private void playerStrikes(EntityDamageByEntityEvent e, Player player, Mob mob) {
        CombatClass job = fighters.job(player);
        CombatStyle style = casting != null ? casting
                : e.getDamager() instanceof AbstractArrow a && !(a instanceof Trident) ? CombatStyle.RANGED : CombatStyle.MELEE;
        if (casting == null && job == CombatClass.MAGE && e.getDamager() == player && staff(player) > 0
                && e.getCause() == DamageCause.ENTITY_ATTACK) {
            e.setCancelled(true);
            bolt(player, mob);
            return;
        }
        int level = fighters.level(player, CombatClass.skillFor(job, style));
        double distance = player.getWorld() == mob.getWorld() ? player.getLocation().distance(mob.getLocation()) : 0;
        e.setDamage(e.getDamage() * CombatClass.damageMultiplier(job, style, level, distance, undead(mob)));
    }

    private static boolean undead(Entity e) {
        return Tag.ENTITY_TYPES_UNDEAD.isTagged(e.getType());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWound(EntityDamageByEntityEvent e) {
        Entity by = e.getDamager() instanceof Projectile p && p.getShooter() instanceof Entity s ? s : e.getDamager();
        if (by instanceof Player player && e.getEntity() instanceof Mob mob && monsters.isMonster(mob)) {
            Fight f = fights.computeIfAbsent(mob.getUniqueId(), id -> new Fight());
            f.damage.merge(player.getUniqueId(), Math.min(e.getFinalDamage(), mob.getHealth()), Double::sum);
            f.style.put(player.getUniqueId(), casting != null ? casting : e.getDamager() instanceof AbstractArrow a && !(a instanceof Trident)
                    ? CombatStyle.RANGED : CombatStyle.MELEE);
            f.last = System.currentTimeMillis();
        }
    }

    /** Deals ability damage, which counts as a blow of the given style. */
    private void strike(Player by, LivingEntity target, double damage, CombatStyle style) {
        casting = style;
        try {
            target.setNoDamageTicks(0);
            target.damage(damage, by);
        } finally {
            casting = null;
        }
    }

    // ------------------------------------------------------------------ rewards

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || !monsters.isMonster(mob)) {
            return;
        }
        Fight f = fights.remove(mob.getUniqueId());
        Map<UUID, Double> damage = f == null ? Map.of() : f.damage;
        double total = damage.values().stream().mapToDouble(Double::doubleValue).sum();
        Optional<MonsterKind> kind = monsters.kind(mob);
        int level = monsters.level(mob);
        double weight = monsters.weight(mob);
        // A boss is a fight of minutes, not seconds, and is worth more than its health alone says.
        boolean boss = kind.filter(MonsterKind::isBoss).isPresent();
        for (UUID id : damage.keySet()) {
            Player p = mob.getServer().getPlayer(id);
            double share = total <= 0 ? 0 : damage.get(id) / total;
            if (p == null || share < 0.05) {
                continue;
            }
            CombatClass job = fighters.job(p);
            String skill = CombatClass.skillFor(job, f.style.get(id));
            double worth = Scaling.worth(fighters.level(p, skill), level);
            if (kind.filter(MonsterKind::isBoss).isEmpty()) {
                worth *= fatigue.record(id, mob.getX(), mob.getZ(), System.currentTimeMillis());
            }
            // Fighting together pays: half the XP is the same however many share the kill.
            long xp = fighters.fromMonster(p, Math.round(Scaling.xp(level, weight) * (0.5 + 0.5 * share) * worth * (monsters.bred(mob) ? 0.3 : 1) * (boss ? BOSS_XP : 1)));
            long coins = monsters.bred(mob) ? 0 : Math.round(Scaling.coins(level, weight) * share * worth * (boss ? BOSS_COINS : 1));
            fighters.train(p, skill, xp);
            fighters.profile(p).purse().deposit(Money.ofCopper(coins));
            Component line = Component.text("+" + xp + " " + skill + " xp", NamedTextColor.AQUA);
            if (coins > 0) {
                line = line.append(Component.text("   +" + Money.ofCopper(coins), NamedTextColor.GOLD));
            }
            Component progress = quests.progress(p, Quest.Type.HUNT, MonsterListener.prey(monsters, mob));
            kind.filter(MonsterKind::isBoss).ifPresent(k -> {
                quests.progress(p, Quest.Type.BOSS, k.id());
                p.sendRichMessage("<gold>You helped slay <white>" + monsters.called(mob, k) + "<gold>: <yellow>" + Money.ofCopper(coins)
                        + "<gold> and <aqua>" + xp + " " + skill + " xp<gold>.");
                // Everyone who fought may find the treasure, so nobody has to race for it.
                if (Math.random() < 0.3) {
                    give(p, Gear.trophy(k));
                    p.sendRichMessage("<gold>Among the remains you find something rare!");
                }
            });
            p.sendActionBar(progress == null ? line : line.append(progress));
            if (job == CombatClass.CLERIC) {
                heal(p, 2);
            }
        }
        lairs.slain(mob, damage.keySet());
    }

    private static void give(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
    }

    /** Forgets fights nobody finished; run every minute. */
    void sweep() {
        long now = System.currentTimeMillis();
        fights.values().removeIf(f -> now - f.last > 5 * 60_000L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        fatigue.forget(e.getPlayer().getUniqueId());
        ready.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ the mage's bolts

    /** The base damage of the staff in hand, or 0 if it's no staff. */
    private static double staff(Player p) {
        return switch (p.getInventory().getItemInMainHand().getType()) {
            case STICK -> 3.5;
            case BLAZE_ROD -> 5;
            case BREEZE_ROD -> 6;
            default -> 0;
        };
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwing(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK)
                && staff(e.getPlayer()) > 0 && fighters.job(e.getPlayer()) == CombatClass.MAGE) {
            bolt(e.getPlayer(), null);
        }
    }

    /** Casts a bolt at {@code clicked}, or at whatever the player is looking at if that's null. */
    private void bolt(Player p, Mob clicked) {
        ItemStack held = p.getInventory().getItemInMainHand();
        if (p.hasCooldown(held) || p.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        double power = staff(p);
        p.setCooldown(held, BOLT_TICKS);
        Location eye = p.getEyeLocation();
        World w = p.getWorld();
        w.playSound(eye, Sound.ENTITY_BLAZE_SHOOT, 0.4f, 1.8f);
        RayTraceResult hit = clicked != null ? null : w.rayTrace(eye, eye.getDirection(), BOLT_RANGE, FluidCollisionMode.NEVER, true, 0.35,
                t -> t != p && monsters.struck(t).filter(m -> !m.isDead()).isPresent());
        Vector end = clicked != null ? clicked.getLocation().add(0, clicked.getHeight() / 2, 0).toVector()
                : hit == null ? eye.toVector().add(eye.getDirection().multiply(BOLT_RANGE)) : hit.getHitPosition();
        Location from = eye.clone().add(eye.getDirection().crossProduct(new Vector(0, 1, 0)).multiply(0.3)).subtract(0, 0.25, 0);
        beam(w, from.toVector(), end);
        Mob target = clicked != null ? clicked : hit == null || hit.getHitEntity() == null ? null : monsters.struck(hit.getHitEntity()).orElse(null);
        if (target == null) {
            return;
        }
        strike(p, target, power, CombatStyle.MAGIC);
        near(target.getLocation(), 4).stream().filter(m -> m != target)
                .min(Comparator.comparingDouble(m -> m.getLocation().distanceSquared(target.getLocation()))).ifPresent(next -> {
                    beam(w, end, next.getLocation().add(0, next.getHeight() / 2, 0).toVector());
                    strike(p, next, power / 2, CombatStyle.MAGIC);
                });
    }

    private static void beam(World w, Vector from, Vector to) {
        Vector way = to.clone().subtract(from);
        int steps = Math.max(1, (int) (way.length() * 2));
        for (int i = 0; i <= steps; i++) {
            Vector at = from.clone().add(way.clone().multiply(i / (double) steps));
            w.spawnParticle(Particle.WITCH, at.getX(), at.getY(), at.getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** Living monsters within {@code radius} blocks. */
    private Collection<Mob> near(Location at, double radius) {
        return at.getNearbyEntitiesByType(Mob.class, radius, m -> monsters.isMonster(m) && !m.isDead());
    }

    // ------------------------------------------------------------------ abilities

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        CombatClass job = p.isSneaking() ? fighters.job(p) : null;
        if (job == null) {
            return;
        }
        Material held = p.getInventory().getItemInMainHand().getType();
        boolean armed = switch (job) {
            case WARRIOR, CLERIC -> Tag.ITEMS_SWORDS.isTagged(held) || Tag.ITEMS_AXES.isTagged(held) || held == Material.MACE;
            case ARCHER -> held == Material.BOW || held == Material.CROSSBOW;
            case MAGE -> staff(p) > 0;
        };
        if (!armed) {
            return; // an ordinary swap of hands
        }
        e.setCancelled(true);
        long wait = ready.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        if (wait > 0) {
            Fighter.hint(p, job.ability() + " is ready in " + (wait + 999) / 1000 + "s", NamedTextColor.GRAY);
            return;
        }
        if (use(job, p)) {
            ready.put(p.getUniqueId(), System.currentTimeMillis() + job.cooldownSeconds() * 1000L);
            Fighter.hint(p, job.ability() + "!", NamedTextColor.GOLD);
        }
    }

    private boolean use(CombatClass job, Player p) {
        World w = p.getWorld();
        Location at = p.getLocation();
        switch (job) {
            case WARRIOR -> {
                w.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6;
                    w.spawnParticle(Particle.SWEEP_ATTACK, at.getX() + Math.cos(a) * 2.5, at.getY() + 1, at.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
                }
                double power = p.getAttribute(Attribute.ATTACK_DAMAGE).getValue() * 1.5;
                for (Mob m : near(at, 4.5)) {
                    strike(p, m, power, CombatStyle.MELEE);
                    Vector away = m.getLocation().toVector().subtract(at.toVector()).setY(0);
                    if (away.lengthSquared() > 0.01) {
                        m.knockback(0.7, -away.getX(), -away.getZ());
                    }
                }
            }
            case ARCHER -> {
                if (p.getGameMode() != GameMode.CREATIVE && !p.getInventory().containsAtLeast(new ItemStack(Material.ARROW), 1)) {
                    Fighter.hint(p, "You're out of arrows.", NamedTextColor.RED);
                    return false;
                }
                if (p.getGameMode() != GameMode.CREATIVE) {
                    p.getInventory().removeItem(new ItemStack(Material.ARROW));
                }
                w.playSound(at, Sound.ENTITY_ARROW_SHOOT, 1.2f, 0.7f);
                for (int i = -2; i <= 2; i++) {
                    Vector dir = p.getEyeLocation().getDirection().rotateAroundY(Math.toRadians(i * 6));
                    Arrow arrow = p.launchProjectile(Arrow.class, dir.multiply(2.6));
                    arrow.setDamage(2.5);
                    arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                }
            }
            case MAGE -> {
                Location eye = p.getEyeLocation();
                RayTraceResult hit = w.rayTrace(eye, eye.getDirection(), BOLT_RANGE, FluidCollisionMode.NEVER, true, 0.4,
                        t -> t != p && monsters.struck(t).isPresent());
                Location centre = hit == null ? eye.clone().add(eye.getDirection().multiply(BOLT_RANGE)) : hit.getHitPosition().toLocation(w);
                beam(w, eye.toVector().subtract(new Vector(0, 0.3, 0)), centre.toVector());
                w.playSound(centre, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
                w.spawnParticle(Particle.FLAME, centre, 120, 1.6, 1, 1.6, 0.06);
                w.spawnParticle(Particle.EXPLOSION, centre, 3, 1, 0.5, 1, 0);
                for (Mob m : near(centre, 4)) {
                    strike(p, m, staff(p) * 2.2, CombatStyle.MAGIC);
                    m.setFireTicks(80);
                }
            }
            case CLERIC -> {
                int level = fighters.level(p, job.job().skillId());
                w.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
                w.spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0), 60, 3, 0.8, 3, 0);
                double given = heal(p, CombatClass.blessing(level)) / 2;
                for (Player friend : at.getNearbyPlayers(8, f -> f != p && !f.isDead())) {
                    double healed = heal(friend, CombatClass.blessing(level));
                    given += healed;
                    if (healed > 0) {
                        Fighter.hint(friend, p.getName() + " blesses you", NamedTextColor.GREEN);
                    }
                }
                for (Mob m : near(at, 7)) {
                    if (undead(m)) {
                        strike(p, m, 5, CombatStyle.MELEE);
                        m.setFireTicks(60);
                    }
                }
                // Only healing that was needed counts, or standing around would train faith.
                fighters.train(p, job.job().skillId(), Math.round(given * 2));
            }
        }
        return true;
    }

    /** Heals a player; returns how much it did. */
    private static double heal(Player p, double amount) {
        double room = p.getAttribute(Attribute.MAX_HEALTH).getValue() - p.getHealth();
        double healed = Math.max(0, Math.min(room, amount));
        if (healed > 0 && !p.isDead()) {
            p.heal(healed);
        }
        return healed;
    }

    /** The copper a lair pays everyone who helped clear it. */
    static long lairCoins(int level) {
        return 30 + 6L * level;
    }
}
