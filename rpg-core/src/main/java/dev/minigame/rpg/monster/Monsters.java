package dev.minigame.rpg.monster;

import dev.minigame.rpg.npc.Mannequins;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Display;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Every monster's level, and the plugin's own monsters ({@link MonsterKind}). Plain Minecraft
 * monsters keep their looks and habits, and get a level that decides their health and damage; it
 * shows above their head when a player nearby can see them.
 */
public final class Monsters {

    static final String TAG = "grassrpg_monster";
    private static final int LABEL_RANGE = 16;
    private static final int LABEL_PERIOD = 10;

    /** One of the plugin's own. */
    private static final class Creature {
        final Mob mob;
        final MonsterKind kind;
        final Body body;
        final TextDisplay label;
        final BossFight fight;

        Creature(Mob mob, MonsterKind kind, Body body, TextDisplay label, BossFight fight) {
            this.mob = mob;
            this.kind = kind;
            this.body = body;
            this.label = label;
            this.fight = fight;
        }
    }

    private final Plugin plugin;
    private final NamespacedKey levelKey;
    private final NamespacedKey kindKey;
    private final NamespacedKey bodyKey;
    private final NamespacedKey bredKey;
    private final NamespacedKey bannerKey;
    private final NamespacedKey calledKey;
    private final Map<UUID, Creature> creatures = new HashMap<>();
    /** The wards bosses hide behind, and whose fight each belongs to. */
    private final Map<UUID, BossFight> wards = new HashMap<>();
    /** Plain monsters whose level is showing. */
    private Set<LivingEntity> labelled = new HashSet<>();
    private int tick;

    public Monsters(Plugin plugin) {
        this.plugin = plugin;
        levelKey = new NamespacedKey(plugin, "level");
        kindKey = new NamespacedKey(plugin, "kind");
        bodyKey = new NamespacedKey(plugin, "body_of");
        bredKey = new NamespacedKey(plugin, "from_spawner");
        bannerKey = new NamespacedKey(plugin, "banner");
        calledKey = new NamespacedKey(plugin, "called");
    }

    /** True for everything that counts as a monster, the plugin's own included. */
    public boolean isMonster(Entity e) {
        return e instanceof Enemy || e instanceof Mob && isOwn(e);
    }

    /** True for the plugin's own monsters. */
    public boolean isOwn(Entity e) {
        return e.getPersistentDataContainer().has(kindKey);
    }

    public Optional<MonsterKind> kind(Entity e) {
        return Optional.ofNullable(e.getPersistentDataContainer().get(kindKey, PersistentDataType.STRING)).flatMap(MonsterKind::byId);
    }

    private java.util.function.BiPredicate<UUID, Player> foes = (banner, p) -> true;

    /** Who the soldiers of a kingdom are at war with. */
    public void setFoes(java.util.function.BiPredicate<UUID, Player> foes) {
        this.foes = foes;
    }

    /** True if this monster would fight this player: soldiers only fight their kingdom's enemies. */
    public boolean foe(Entity monster, Player p) {
        return banner(monster).map(b -> foes.test(b, p)).orElse(true);
    }

    /** The kingdom it fights for, if it's a soldier. */
    public Optional<UUID> banner(Entity e) {
        return Optional.ofNullable(e.getPersistentDataContainer().get(bannerKey, PersistentDataType.STRING)).map(UUID::fromString);
    }

    /** What one of the plugin's own is called: by name if it has one. */
    public String called(Entity e, MonsterKind kind) {
        return e.getPersistentDataContainer().getOrDefault(calledKey, PersistentDataType.STRING, kind.displayName());
    }

    public int level(Entity e) {
        return e.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 1);
    }

    public boolean hasLevel(Entity e) {
        return e.getPersistentDataContainer().has(levelKey);
    }

    /** True if it came out of a spawner, and so is worth less. */
    public boolean bred(Entity e) {
        return e.getPersistentDataContainer().has(bredKey);
    }

    /** The monster a player has hit: the mob behind the body, or the thing itself. Empty if it's no monster. */
    public Optional<Mob> struck(Entity hit) {
        String owner = hit.getPersistentDataContainer().get(bodyKey, PersistentDataType.STRING);
        Creature c = owner == null ? null : creatures.get(UUID.fromString(owner));
        return c != null ? Optional.of(c.mob) : hit instanceof Mob m && isMonster(m) ? Optional.of(m) : Optional.empty();
    }

    public boolean isBody(Entity e) {
        return e.getPersistentDataContainer().has(bodyKey);
    }

    /** How tough this one is for its level; see {@link Scaling#weight}. */
    public double weight(LivingEntity e) {
        return kind(e).map(MonsterKind::weight).orElseGet(() -> {
            if (legend(e)) {
                return 40.0;
            }
            var health = e.getAttribute(Attribute.MAX_HEALTH);
            return health == null ? 1.0 : Scaling.weight(health.getBaseValue() / Scaling.health(level(e)));
        });
    }

    /** Minecraft's own bosses, which are hard enough as they are. */
    private static boolean legend(Entity e) {
        return e instanceof EnderDragon || e instanceof Wither || e instanceof Warden;
    }

    /** Gives a plain monster its level, if it has none yet. */
    public void adopt(LivingEntity e, int level, boolean fromSpawner) {
        if (hasLevel(e) || isOwn(e)) {
            return;
        }
        int at = legend(e) ? Scaling.MAX_LEVEL : Scaling.clamp(level);
        e.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, at);
        if (fromSpawner) {
            e.getPersistentDataContainer().set(bredKey, PersistentDataType.BOOLEAN, true);
        }
        var health = e.getAttribute(Attribute.MAX_HEALTH);
        if (health != null && !legend(e) && e.getHealth() > 0) {
            double part = e.getHealth() / health.getValue();
            health.setBaseValue(health.getBaseValue() * Scaling.health(at));
            e.setHealth(Math.min(1, part) * health.getValue());
        }
    }

    /** How many times its usual damage a monster does. */
    public double damage(Entity e, boolean explosion) {
        return legend(e) ? 1 : Scaling.damage(level(e), explosion);
    }

    /** Brings one of the plugin's own monsters into the world. It isn't saved: it's gone when its chunk unloads. */
    public Mob spawn(MonsterKind kind, Location at, int level) {
        return spawn(kind, at, level, null, null);
    }

    /**
     * @param banner the kingdom it fights for, or null
     * @param called what it's called, or null to go by its kind
     */
    public Mob spawn(MonsterKind kind, Location at, int level, UUID banner, String called) {
        int lvl = Scaling.clamp(level);
        Class<? extends Mob> mind = switch (kind.mind()) {
            case ZOMBIE -> Zombie.class;
            case SKELETON -> org.bukkit.entity.Skeleton.class;
            case WOLF -> Wolf.class;
            case GOLEM -> IronGolem.class;
        };
        Mob mob = at.getWorld().spawn(at, mind, false, m -> {
            m.getPersistentDataContainer().set(kindKey, PersistentDataType.STRING, kind.id());
            m.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, lvl);
            if (banner != null) {
                m.getPersistentDataContainer().set(bannerKey, PersistentDataType.STRING, banner.toString());
            }
            if (called != null) {
                m.getPersistentDataContainer().set(calledKey, PersistentDataType.STRING, called);
            }
            m.addScoreboardTag(TAG);
            m.setPersistent(false);
            m.setCanPickupItems(false);
            m.setSilent(Voices.own(kind));
            m.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
            set(m, Attribute.MAX_HEALTH, kind.health() * Scaling.health(lvl));
            m.setHealth(m.getAttribute(Attribute.MAX_HEALTH).getValue());
            set(m, Attribute.ATTACK_DAMAGE, kind.damage());
            set(m, Attribute.MOVEMENT_SPEED, kind.speed());
            set(m, Attribute.FOLLOW_RANGE, kind.isBoss() ? 40 : 26);
            set(m, Attribute.SCALE, kind.scale());
            set(m, Attribute.STEP_HEIGHT, 1.1);
            set(m, Attribute.KNOCKBACK_RESISTANCE, kind.isBoss() ? 0.9 : kind == MonsterKind.BRUTE || kind.mind() == MonsterKind.Mind.GOLEM ? 0.6 : 0);
            if (kind.sting() == MonsterKind.Sting.FIRE) {
                m.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
            }
            switch (m) {
                case Zombie z -> {
                    z.setAdult();
                    z.setCanBreakDoors(false);
                    z.setShouldBurnInDay(false);
                }
                case org.bukkit.entity.Skeleton s -> {
                    s.setShouldBurnInDay(false);
                    // It needs a bow to shoot with, but the one players see is in its body's hands.
                    s.getEquipment().setItemInMainHand(Mannequins.model(Material.BOW, "grassrpg:empty"));
                    s.getEquipment().setItemInMainHandDropChance(0);
                }
                case Wolf w -> {
                    w.setAdult();
                    w.setAngry(true);
                }
                default -> {
                }
            }
        });
        Body body = kind.person() ? new PersonBody(kind, mob, bodyKey, TAG) : new BeastBody(kind, mob, plugin, TAG);
        TextDisplay label = mob.getWorld().spawn(mob.getLocation(), TextDisplay.class, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setPersistent(false);
            t.setViewRange(kind.isBoss() ? 0.8f : 0.35f);
            t.addScoreboardTag(TAG);
        });
        mob.addPassenger(label);
        float top = (float) (kind.scale() * switch (kind.mind()) {
            case WOLF -> kind == MonsterKind.SCORPION ? 1.6 : 1.3;
            case GOLEM -> 3.1;
            default -> 2.35;
        });
        float lift = (float) (label.getLocation().getY() - mob.getLocation().getY());
        label.setTransformation(new Transformation(new Vector3f(0, top - lift, 0), new Quaternionf(), new Vector3f(1), new Quaternionf()));
        Creature c = new Creature(mob, kind, body, label, kind.isBoss() ? new BossFight(this, plugin, mob, kind) : null);
        creatures.put(mob.getUniqueId(), c);
        label.text(text(mob));
        return mob;
    }

    private static void set(Mob m, Attribute what, double value) {
        var a = m.getAttribute(what);
        if (a == null) {
            m.registerAttribute(what);
            a = m.getAttribute(what);
        }
        if (a != null) {
            a.setBaseValue(value);
        }
    }

    /** What hangs above a monster's head. */
    Component text(LivingEntity e) {
        var max = e.getAttribute(Attribute.MAX_HEALTH);
        Component name = kind(e).map(k -> (Component) Component.text(called(e, k), k.isBoss() ? NamedTextColor.GOLD : NamedTextColor.WHITE))
                .orElseGet(() -> Component.translatable(e.getType().translationKey(), NamedTextColor.WHITE));
        return Component.text("Lv " + level(e) + " ", NamedTextColor.YELLOW).append(name)
                .append(Component.text(" " + (int) Math.ceil(e.getHealth()) + "/" + (int) Math.ceil(max == null ? e.getHealth() : max.getValue()), NamedTextColor.RED));
    }

    /** A monster's name and level, for telling people about it. */
    Component name(LivingEntity e) {
        MonsterKind kind = kind(e).orElse(null);
        if (kind != null && kind.isBoss()) {
            return Component.text(called(e, kind));
        }
        boolean own = kind == null && e.customName() != null && !labelled.contains(e);
        Component name = kind != null ? Component.text(kind.displayName())
                : own ? e.customName() : Component.translatable(e.getType().translationKey());
        return hasLevel(e) ? Component.text("a level " + level(e) + " ").append(name)
                : own ? name : Component.text("a ").append(name);
    }

    /** Runs every tick. */
    public void tick() {
        tick++;
        for (Creature c : new ArrayList<>(creatures.values())) {
            if (c.mob.isDead() || !c.mob.isValid()) {
                discard(c, c.mob.isDead());
                continue;
            }
            c.body.tick(c.mob);
            if (c.fight != null) {
                c.fight.tick();
            }
            if (tick % 20 == 0 && !c.kind.person()) {
                seek(c.mob);
            }
        }
        if (tick % LABEL_PERIOD == 0) {
            showLabels();
        }
    }

    /** Wolves and golems don't go after people by themselves. */
    private static void seek(Mob mob) {
        if (mob instanceof Wolf w) {
            w.setAngry(true);
        }
        if (mob.getTarget() instanceof Player p && p.isValid() && fair(p) && p.getWorld() == mob.getWorld()) {
            return;
        }
        double range = mob.getAttribute(Attribute.FOLLOW_RANGE).getValue() * 0.75;
        Player best = null;
        double bestD = range * range;
        for (Player p : mob.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(mob.getLocation());
            if (d <= bestD && fair(p) && mob.hasLineOfSight(p)) {
                best = p;
                bestD = d;
            }
        }
        mob.setTarget(best);
    }

    /** True if monsters can hurt this player. */
    static boolean fair(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    private void showLabels() {
        Set<LivingEntity> seen = new HashSet<>();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            for (Entity e : p.getNearbyEntities(LABEL_RANGE, LABEL_RANGE / 2.0, LABEL_RANGE)) {
                if (e instanceof Enemy && e instanceof LivingEntity m && !isOwn(m) && hasLevel(m) && !m.isDead() && !m.isInvisible()
                        && !seen.contains(m) && (labelled.contains(m) || m.customName() == null) && p.hasLineOfSight(m)) {
                    seen.add(m);
                    m.customName(text(m));
                    m.setCustomNameVisible(true);
                }
            }
        }
        labelled.stream().filter(m -> !seen.contains(m)).forEach(Monsters::unname);
        labelled = seen;
    }

    /**
     * Takes our label off a monster we aren't showing one on: the server went down, or it turned into
     * something else, while the label was up.
     */
    void cleanse(LivingEntity m) {
        Component name = m.customName();
        if (name != null && !isOwn(m) && !labelled.contains(m)
                && PlainTextComponentSerializer.plainText().serialize(name).matches("Lv \\d+ .* \\d+/\\d+")) {
            unname(m);
        }
    }

    /** A player has given a monster a name of its own, so our label makes way for it. */
    void named(LivingEntity m) {
        if (labelled.remove(m)) {
            m.setCustomNameVisible(false);
        }
    }

    private static void unname(LivingEntity m) {
        m.customName(null);
        m.setCustomNameVisible(false);
    }

    /** Called when a monster has been hurt and is about to lose {@code damage} health. */
    void wasHurt(LivingEntity e, double damage) {
        Creature c = creatures.get(e.getUniqueId());
        if (c != null) {
            c.body.hurt();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (c.label.isValid()) {
                    c.label.text(text(c.mob));
                }
            });
        } else if (labelled.contains(e) && damage >= e.getHealth()) {
            labelled.remove(e);
            unname(e); // or the server writes a line in its log for every named monster that dies
        }
    }

    void struckAt(Entity attacker) {
        Creature c = creatures.get(attacker.getUniqueId());
        if (c != null) {
            c.body.attack();
        }
    }

    private BossFight fight(Entity e) {
        Creature c = creatures.get(e.getUniqueId());
        return c == null ? null : c.fight;
    }

    /** True for a boss that can't be hurt just now. */
    public boolean guarded(Entity e) {
        BossFight f = fight(e);
        return f != null && f.guarded();
    }

    /** How much harder than usual this monster is hit just now. */
    public double frailty(Entity e) {
        BossFight f = fight(e);
        return f == null ? 1 : f.frailty();
    }

    /** {@code by} hit a boss that couldn't be hurt. */
    void shrugged(Entity boss, Player by) {
        BossFight f = fight(boss);
        if (f != null) {
            f.shrugged(by);
        }
    }

    /** {@code by} landed a blow on this monster. */
    void struckBy(Entity e, Player by) {
        BossFight f = fight(e);
        if (f != null) {
            f.struck(by);
        }
    }

    public boolean isWard(Entity e) {
        return wards.containsKey(e.getUniqueId());
    }

    void wardStruck(Entity ward, Player by) {
        BossFight f = wards.get(ward.getUniqueId());
        if (f != null) {
            f.wardStruck(ward, by);
        }
    }

    void wardRaised(Entity ward, BossFight fight) {
        wards.put(ward.getUniqueId(), fight);
    }

    void wardGone(Entity ward) {
        wards.remove(ward.getUniqueId());
    }

    /** Takes one of the plugin's own out of the world. */
    public void remove(Mob mob) {
        gone(mob);
        mob.remove();
    }

    /** One of the plugin's own has left the world without dying. */
    void gone(Mob mob) {
        Creature c = creatures.get(mob.getUniqueId());
        if (c != null) {
            discard(c, false);
        }
    }

    private void discard(Creature c, boolean died) {
        creatures.remove(c.mob.getUniqueId());
        c.label.remove();
        if (c.fight != null) {
            c.fight.end();
        }
        if (died) {
            c.body.die();
        } else {
            c.body.remove();
        }
    }

    /** The plugin's own monsters within {@code range} of here. */
    public int count(Location at, double range) {
        return (int) creatures.values().stream().filter(c -> c.mob.getWorld() == at.getWorld()
                && c.mob.getLocation().distanceSquared(at) <= range * range).count();
    }

    /** Removes all of the plugin's own monsters, and the level above every other. */
    public void clear(Iterable<World> worlds) {
        List.copyOf(creatures.values()).forEach(c -> remove(c.mob));
        labelled.forEach(Monsters::unname);
        labelled.clear();
        for (World w : worlds) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
    }
}
