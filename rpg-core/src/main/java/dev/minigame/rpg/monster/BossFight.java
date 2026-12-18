package dev.minigame.rpg.monster;

import dev.minigame.rpg.monster.BossStages.Backlash;
import dev.minigame.rpg.monster.BossStages.Opening;
import dev.minigame.rpg.monster.BossStages.Trial;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * What makes a boss more than a big monster. A health bar for everyone near; three stages, each
 * opening with a roar, helpers and a trial (see {@link BossStages}): wards to smash while the boss
 * can't be hurt, a spell to interrupt, or safe ground to find. Between trials it has a special attack
 * that can be seen coming and stepped out of, and in its last stage it's quicker about everything.
 */
final class BossFight {

    private static final int BAR_RANGE = 48;
    private static final int WIND_UP = 30;
    private static final int FIGHT_RANGE = 24;
    /** The breather between stages, in ticks, while the boss can't be hurt. */
    private static final int SHIFT = 40;

    private final Monsters monsters;
    private final Plugin plugin;
    private final Mob mob;
    private final MonsterKind kind;
    private final BossBar bar;
    private final Component title;
    private final Set<UUID> watching = new HashSet<>();
    private final List<Mob> helpers = new ArrayList<>();
    private final Random rng = new Random();
    private int tick;
    private int stage = 1;
    private int nextSpecial = 100;
    private int specials;

    // The trial under way, if any
    private final List<ArmorStand> wards = new ArrayList<>();
    private final Map<UUID, Integer> wardHealth = new HashMap<>();
    private final Map<UUID, Integer> lastBlow = new HashMap<>();
    private Opening spell;
    private int spellUntil;
    private int spellHits;
    private int spellNeed;
    private int safeUntil;
    private int shiftUntil;
    private int stunUntil;
    private int shieldNoticed;

    BossFight(Monsters monsters, Plugin plugin, Mob mob, MonsterKind kind) {
        this.monsters = monsters;
        this.plugin = plugin;
        this.mob = mob;
        this.kind = kind;
        this.title = Component.text(monsters.called(mob, kind) + " - level " + monsters.level(mob), NamedTextColor.GOLD);
        this.bar = BossBar.bossBar(title, 1f,
                switch (kind.boss()) {
                    case KING, CAPTAIN -> BossBar.Color.RED;
                    case CROWN -> BossBar.Color.PURPLE;
                    case ALPHA -> BossBar.Color.WHITE;
                    case GIANT, QUEEN -> BossBar.Color.GREEN;
                    case PHARAOH -> BossBar.Color.YELLOW;
                    case EMBER -> BossBar.Color.RED;
                }, BossBar.Overlay.NOTCHED_10);
    }

    void tick() {
        tick++;
        if (spell != null) {
            castTick();
        }
        if (tick % 10 != 0) {
            return;
        }
        double part = mob.getHealth() / mob.getAttribute(Attribute.MAX_HEALTH).getValue();
        bar.progress((float) Math.max(0, Math.min(1, part)));
        showBar();
        if (stunUntil > 0 && tick >= stunUntil) {
            stunUntil = 0;
            mob.setAware(true);
        }
        if (!wards.isEmpty()) {
            wardTick();
        }
        int now = BossStages.stage(part);
        if (now > stage) {
            stage = now;
            shift();
            return;
        }
        if (busy()) {
            return;
        }
        if (tick >= nextSpecial && mob.getTarget() instanceof Player p && p.getWorld() == mob.getWorld()
                && p.getLocation().distanceSquared(mob.getLocation()) < 22 * 22) {
            nextSpecial = tick + (stage == 3 ? 100 : 160);
            specials++;
            // Every third, once the fight is under way, the trial of a stage comes round again (not the wards, which are once).
            Opening again = specials % 3 == 0 ? repeatable() : null;
            if (again != null) {
                begin(again);
            } else {
                special(p);
            }
        }
    }

    /** True while the boss can't be hurt: it's between stages, or its wards stand. */
    boolean guarded() {
        return tick < shiftUntil || !wards.isEmpty();
    }

    /** How much harder it's hit just now. */
    double frailty() {
        return stunUntil > 0 ? BossStages.STUNNED_HARM : 1;
    }

    /** Someone hit it while it couldn't be hurt. */
    void shrugged(Player p) {
        if (tick - shieldNoticed > 20 || !watching.contains(p.getUniqueId())) {
            shieldNoticed = tick;
            p.sendActionBar(Component.text(wards.isEmpty() ? "It can't be hurt just now!" : "Shielded! Break the "
                    + plural(spellName()) + " first!", NamedTextColor.RED));
            p.playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.8f, 0.8f);
        }
    }

    private String spellName() {
        return BossStages.opening(kind.boss(), stage).name();
    }

    private static String plural(String name) {
        return name.endsWith("s") ? name : name + "s";
    }

    /** A player landed a blow on the boss. */
    void struck(Player p) {
        if (spell == null) {
            return;
        }
        Integer last = lastBlow.get(p.getUniqueId());
        if (last != null && tick - last < 4) {
            return; // one volley is one blow
        }
        lastBlow.put(p.getUniqueId(), tick);
        spellHits++;
        mob.getWorld().playSound(mob.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 1.2f, 0.6f + 0.1f * spellHits);
        if (spellHits >= spellNeed) {
            broken("The " + spell.name() + " is broken!");
            spell = null;
            bar.name(title);
        }
    }

    // ------------------------------------------------------------------ stages

    private boolean busy() {
        return spell != null || tick < safeUntil || tick < shiftUntil || stunUntil > 0 || !wards.isEmpty();
    }

    private Opening repeatable() {
        Opening best = null;
        for (int s = 2; s <= stage; s++) {
            Opening o = BossStages.opening(kind.boss(), s);
            if (o.trial() != Trial.WARDS) {
                best = o;
            }
        }
        return best;
    }

    /** Into the next stage: a roar, a shove back, helpers, and after a breath its trial. */
    private void shift() {
        endSpell();
        stunUntil = 0;
        mob.setAware(true);
        shiftUntil = tick + SHIFT;
        Location at = mob.getLocation();
        mob.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, stage == 3 ? 0.6f : 0.8f);
        mob.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at.clone().add(0, 1, 0), 1);
        ring(at, 7, Particle.CLOUD);
        for (Player p : fighters()) {
            Vector away = p.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() < 7 * 7) {
                p.setVelocity(away.add(new Vector(0.01, 0, 0)).normalize().multiply(1.1).setY(0.6));
            }
        }
        Opening o = BossStages.opening(kind.boss(), stage);
        showTitle(Component.text(stage == 2 ? "Stage II" : "Final Stage", NamedTextColor.GOLD),
                Component.text(monsters.called(mob, kind) + ": " + o.name(), NamedTextColor.YELLOW));
        callHelp();
        if (stage == 3 && kind.boss() != MonsterKind.Boss.GIANT) {
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
        }
        later(SHIFT, () -> begin(o));
    }

    private void begin(Opening o) {
        switch (o.trial()) {
            case WARDS -> raiseWards(o);
            case SPELL -> cast(o);
            case SAFE -> safeGround(o);
        }
    }

    /** Players in the fight: near, and on the other side. */
    private List<Player> fighters() {
        List<Player> out = new ArrayList<>();
        for (Player p : mob.getWorld().getPlayers()) {
            if (Monsters.fair(p) && monsters.foe(mob, p) && p.getLocation().distanceSquared(mob.getLocation()) < FIGHT_RANGE * FIGHT_RANGE) {
                out.add(p);
            }
        }
        return out;
    }

    private void showTitle(Component big, Component small) {
        Title t = Title.title(big, small, Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(500)));
        for (UUID id : watching) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                p.showTitle(t);
            }
        }
    }

    /** Staggered: it stops, and takes harder blows for a while. */
    private void broken(String line) {
        stunUntil = tick + BossStages.STUN_TICKS;
        mob.setAware(false);
        mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.5f, 0.7f);
        mob.getWorld().spawnParticle(Particle.CRIT, mob.getLocation().add(0, mob.getHeight() * 0.8, 0), 40, 0.6, 0.6, 0.6, 0.3);
        showTitle(Component.empty(), Component.text(line + " It staggers!", NamedTextColor.GREEN));
    }

    // ------------------------------------------------------------------ wards

    private void raiseWards(Opening o) {
        List<Player> who = fighters();
        int n = BossStages.wards(who.size());
        Location at = mob.getLocation();
        double turn = rng.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = turn + i * Math.PI * 2 / n + (rng.nextDouble() - 0.5) * 0.4;
            double far = 7 + rng.nextDouble() * 3;
            Location spot = Places.standing(at.clone().add(Math.cos(a) * far, 0, Math.sin(a) * far));
            if (spot == null) {
                spot = Places.standing(at.clone().add(Math.cos(a) * 3, 0, Math.sin(a) * 3));
            }
            if (spot == null) {
                continue;
            }
            ArmorStand ward = mob.getWorld().spawn(spot, ArmorStand.class, s -> {
                s.setInvisible(true);
                s.setGravity(false);
                s.setPersistent(false);
                s.setBasePlate(false);
                s.setGlowing(true);
                s.addScoreboardTag(Monsters.TAG);
                s.getEquipment().setHelmet(new ItemStack(o.look()));
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    s.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                    s.addEquipmentLock(slot, ArmorStand.LockType.ADDING);
                }
                s.setCustomNameVisible(true);
            });
            wards.add(ward);
            wardHealth.put(ward.getUniqueId(), BossStages.WARD_HITS);
            monsters.wardRaised(ward, this);
            name(ward, o);
            spot.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, spot.clone().add(0, 1.5, 0), 30, 0.3, 0.6, 0.3, 0.2);
        }
        if (wards.isEmpty()) {
            return; // nowhere to put them: no trial this time
        }
        mob.getWorld().playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 2f, 0.6f);
        say(monsters.called(mob, kind) + " hides behind " + wards.size() + " " + plural(o.name()).toLowerCase() + ". Smash them!");
    }

    private void name(ArmorStand ward, Opening o) {
        int left = wardHealth.getOrDefault(ward.getUniqueId(), 0);
        ward.customName(Component.text(o.name() + " ", NamedTextColor.AQUA)
                .append(Component.text("■".repeat(left), NamedTextColor.RED))
                .append(Component.text("■".repeat(BossStages.WARD_HITS - left), NamedTextColor.DARK_GRAY)));
    }

    /** A player hit one of this fight's wards. */
    void wardStruck(Entity ward, Player p) {
        Integer left = wardHealth.get(ward.getUniqueId());
        if (left == null || !(ward instanceof ArmorStand stand)) {
            return;
        }
        Integer last = lastBlow.get(p.getUniqueId());
        if (last != null && tick - last < 4) {
            return;
        }
        lastBlow.put(p.getUniqueId(), tick);
        left--;
        Location at = stand.getLocation().add(0, 1.6, 0);
        Opening o = BossStages.opening(kind.boss(), stage);
        if (left > 0) {
            wardHealth.put(ward.getUniqueId(), left);
            name(stand, o);
            stand.getWorld().playSound(at, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.4f + 0.1f * left);
            stand.getWorld().spawnParticle(Particle.BLOCK, at, 15, 0.25, 0.25, 0.25, o.look().createBlockData());
            return;
        }
        wardHealth.remove(ward.getUniqueId());
        wards.remove(stand);
        monsters.wardGone(stand);
        stand.getWorld().playSound(at, Sound.BLOCK_GLASS_BREAK, 1.5f, 0.7f);
        stand.getWorld().spawnParticle(Particle.BLOCK, at, 60, 0.4, 0.4, 0.4, o.look().createBlockData());
        stand.remove();
        if (wards.isEmpty()) {
            broken("The last " + o.name().toLowerCase() + " falls!");
        } else {
            say(wards.size() + " " + (wards.size() == 1 ? o.name().toLowerCase() : plural(o.name()).toLowerCase()) + " left.");
        }
    }

    private void wardTick() {
        wards.removeIf(w -> {
            if (w.isValid()) {
                return false;
            }
            monsters.wardGone(w);
            return true;
        });
        if (wards.isEmpty()) {
            return;
        }
        Location top = mob.getLocation().add(0, mob.getHeight() * 0.7, 0);
        for (ArmorStand w : wards) {
            line(w.getLocation().add(0, 1.6, 0).toVector(), top.toVector(), Particle.END_ROD);
        }
        if (tick % 20 == 0) {
            double max = mob.getAttribute(Attribute.MAX_HEALTH).getValue();
            mob.setHealth(Math.min(max, mob.getHealth() + max * 0.01));
        }
    }

    private void dropWards() {
        for (ArmorStand w : wards) {
            monsters.wardGone(w);
            w.remove();
        }
        wards.clear();
        wardHealth.clear();
    }

    // ------------------------------------------------------------------ spells

    private void cast(Opening o) {
        spell = o;
        spellHits = 0;
        spellNeed = BossStages.spellHits(fighters().size());
        spellUntil = tick + BossStages.SPELL_TICKS;
        lastBlow.clear();
        mob.setAware(false);
        monsters.struckAt(mob);
        mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 2.5f, 0.6f);
        showTitle(Component.empty(), Component.text(monsters.called(mob, kind) + " casts " + o.name() + ". Hit it to stop it!", NamedTextColor.LIGHT_PURPLE));
    }

    private void castTick() {
        int left = spellUntil - tick;
        if (left % 5 == 0) {
            bar.name(Component.text("Casting " + spell.name() + ": ", NamedTextColor.LIGHT_PURPLE)
                    .append(Component.text(spellHits + "/" + spellNeed + " blows", NamedTextColor.WHITE))
                    .append(Component.text("  " + (left + 19) / 20 + "s", NamedTextColor.GRAY)));
            double a = tick * 0.4;
            Location at = mob.getLocation();
            for (int i = 0; i < 3; i++) {
                double b = a + i * Math.PI * 2 / 3;
                mob.getWorld().spawnParticle(Particle.WITCH, at.getX() + Math.cos(b) * 1.6, at.getY() + 0.3 + (tick % 40) / 20.0,
                        at.getZ() + Math.sin(b) * 1.6, 2, 0, 0, 0, 0);
            }
        }
        if (left > 0) {
            return;
        }
        Opening o = spell;
        endSpell();
        mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 2.5f, 0.5f);
        switch (o.backlash()) {
            case HEAL -> {
                double max = mob.getAttribute(Attribute.MAX_HEALTH).getValue();
                mob.setHealth(Math.min(max, mob.getHealth() + max * 0.12));
                mob.getWorld().spawnParticle(Particle.HEART, mob.getLocation().add(0, mob.getHeight(), 0), 12, 0.8, 0.5, 0.8);
                say("The " + o.name().toLowerCase() + " heals " + monsters.called(mob, kind) + ", and its followers answer!");
                summon(helpersOf().subList(0, Math.min(2, helpersOf().size())));
            }
            case HELP -> {
                say("The " + o.name().toLowerCase() + " is answered!");
                summon(helpersOf());
            }
            case BLAST -> {
                say("The " + o.name().toLowerCase() + " falls on everyone!");
                Location at = mob.getLocation();
                ring(at, 6, Particle.FLAME);
                for (Player p : fighters()) {
                    hurt(p, 13, p.getLocation().toVector().subtract(at.toVector()));
                }
            }
        }
    }

    private void endSpell() {
        if (spell != null) {
            spell = null;
            bar.name(title);
            mob.setAware(true);
        }
    }

    // ------------------------------------------------------------------ safe ground

    private void safeGround(Opening o) {
        Location at = mob.getLocation();
        List<Location> safe = new ArrayList<>();
        double turn = rng.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 3; i++) {
            double a = turn + i * Math.PI * 2 / 3;
            double far = 6 + rng.nextDouble() * 5;
            Location spot = Places.standing(at.clone().add(Math.cos(a) * far, 0, Math.sin(a) * far));
            if (spot != null) {
                safe.add(spot);
            }
        }
        if (safe.isEmpty()) {
            return;
        }
        safeUntil = tick + BossStages.SAFE_TICKS + 10;
        mob.setAware(false);
        monsters.struckAt(mob);
        mob.getWorld().playSound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 2.5f, 0.6f);
        showTitle(Component.text(o.name(), NamedTextColor.RED), Component.text("Get into a green circle!", NamedTextColor.GREEN));
        Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(200, 30, 20), 1.6f);
        for (int t = 0; t < BossStages.SAFE_TICKS; t += 5) {
            later(t, () -> {
                for (Location s : safe) {
                    for (int i = 0; i < 24; i++) {
                        double a = i / 24.0 * Math.PI * 2;
                        s.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, s.getX() + Math.cos(a) * 2.5, s.getY() + 0.2,
                                s.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
                    }
                }
                Location c = mob.getLocation();
                for (int i = 0; i < 60; i++) {
                    double a = rng.nextDouble() * Math.PI * 2;
                    double r = Math.sqrt(rng.nextDouble()) * 16;
                    c.getWorld().spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * r, c.getY() + 0.3, c.getZ() + Math.sin(a) * r, 1, red);
                }
            });
        }
        later(BossStages.SAFE_TICKS, () -> {
            Location c = mob.getLocation();
            mob.setAware(true);
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 2.5f, 0.5f);
            c.getWorld().spawnParticle(Particle.EXPLOSION, c, 25, 8, 0.5, 8, 0);
            for (Player p : fighters()) {
                Location l = p.getLocation();
                boolean inside = safe.stream().anyMatch(s -> s.getWorld() == l.getWorld()
                        && Math.hypot(s.getX() - l.getX(), s.getZ() - l.getZ()) <= 2.7 && Math.abs(s.getY() - l.getY()) < 3);
                if (!inside && Math.hypot(l.getX() - c.getX(), l.getZ() - c.getZ()) <= 18 && Math.abs(l.getY() - c.getY()) < 5) {
                    hurt(p, 13, l.toVector().subtract(c.toVector()));
                }
            }
        });
    }

    // ------------------------------------------------------------------ the rest

    private void showBar() {
        for (Player p : mob.getWorld().getPlayers()) {
            boolean near = p.getLocation().distanceSquared(mob.getLocation()) < BAR_RANGE * BAR_RANGE;
            if (near && watching.add(p.getUniqueId())) {
                p.showBossBar(bar);
            } else if (!near && watching.remove(p.getUniqueId())) {
                p.hideBossBar(bar);
            }
        }
        // Whoever left the world, or the server and came back.
        watching.removeIf(id -> {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null && p.getWorld() != mob.getWorld()) {
                p.hideBossBar(bar);
            }
            return p == null || p.getWorld() != mob.getWorld();
        });
    }

    private void callHelp() {
        say(switch (kind.boss()) {
            case CAPTAIN -> "Guards, to me! Hold the castle!";
            case CROWN -> "You would take my crown? Knights, show them how we keep it!";
            case KING -> "To me, you dogs! Earn your keep!";
            case ALPHA -> "Greymaw howls, and the hills answer.";
            case GIANT -> "The ground splits. The Colossus grows angrier.";
            case QUEEN -> "The forest remembers you. Wardens, to your queen!";
            case PHARAOH -> "Rise. Your king is not finished with you.";
            case EMBER -> "Burn with me! All of you, burn!";
        });
        Location at = mob.getLocation();
        mob.getWorld().playSound(at, switch (kind.boss()) {
            case KING, CAPTAIN, CROWN -> Sound.EVENT_RAID_HORN;
            case ALPHA -> Sound.ENTITY_WOLF_GROWL;
            case GIANT -> Sound.ENTITY_WARDEN_ROAR;
            case QUEEN -> Sound.BLOCK_BELL_RESONATE;
            case PHARAOH -> Sound.ENTITY_HUSK_AMBIENT;
            case EMBER -> Sound.ENTITY_BLAZE_AMBIENT;
        }, 3f, 0.8f);
        if (kind.boss() == MonsterKind.Boss.GIANT) {
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, stage - 2, false, false));
            return;
        }
        summon(helpersOf());
    }

    private List<MonsterKind> helpersOf() {
        return switch (kind.boss()) {
            case KING -> List.of(MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER, MonsterKind.BANDIT);
            case ALPHA -> List.of(MonsterKind.DIRE_WOLF, MonsterKind.DIRE_WOLF, MonsterKind.DIRE_WOLF);
            case QUEEN -> List.of(MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER, MonsterKind.ELF_ARCHER);
            case PHARAOH -> List.of(MonsterKind.MUMMY, MonsterKind.MUMMY, MonsterKind.SCORPION);
            case EMBER -> List.of(MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.EMBER_CULTIST);
            case CAPTAIN -> List.of(MonsterKind.SOLDIER, MonsterKind.LONGBOWMAN);
            case CROWN -> List.of(MonsterKind.KNIGHT, MonsterKind.KNIGHT, MonsterKind.LONGBOWMAN);
            case GIANT -> List.of();
        };
    }

    private void summon(List<MonsterKind> who) {
        Location at = mob.getLocation();
        for (MonsterKind k : who) {
            double angle = rng.nextDouble() * Math.PI * 2;
            Location spot = Places.standing(at.clone().add(Math.cos(angle) * 4, 0, Math.sin(angle) * 4));
            helpers.add(monsters.spawn(k, spot == null ? at : spot, Math.max(1, monsters.level(mob) - 4),
                    monsters.banner(mob).orElse(null), null));
        }
    }

    private void say(String line) {
        for (UUID id : watching) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                p.sendMessage(Component.text(line, NamedTextColor.GOLD));
            }
        }
    }

    private void special(Player target) {
        switch (kind.boss()) {
            case KING, ALPHA, CAPTAIN -> {
                // A leap at whoever it's after, landing on a marked spot.
                Location land = target.getLocation();
                boolean king = kind.boss() != MonsterKind.Boss.ALPHA;
                mark(land, 2.5);
                mob.getWorld().playSound(mob.getLocation(), king ? Sound.ENTITY_RAVAGER_ROAR : Sound.ENTITY_WOLF_GROWL, 2f, 0.7f);
                later(WIND_UP - 14, () -> {
                    Vector way = land.toVector().subtract(mob.getLocation().toVector());
                    mob.setVelocity(way.multiply(0.12).setY(Math.min(1, 0.45 + way.length() * 0.2)));
                });
                later(WIND_UP, () -> blast(land, 2.5, king ? 10 : 8));
            }
            case GIANT -> {
                // The ground around it shakes: get away.
                Location here = mob.getLocation();
                mob.setAware(false);
                monsters.struckAt(mob);
                mark(here, 6);
                mob.getWorld().playSound(here, Sound.BLOCK_GRINDSTONE_USE, 2f, 0.5f);
                later(WIND_UP, () -> {
                    mob.setAware(true);
                    monsters.struckAt(mob);
                    blast(mob.getLocation(), 6, 12);
                });
            }
            case QUEEN, CROWN -> {
                // Thorns come up, or arrows down, on everyone who's in the fight.
                boolean crown = kind.boss() == MonsterKind.Boss.CROWN;
                mob.getWorld().playSound(mob.getLocation(), crown ? Sound.ITEM_CROSSBOW_SHOOT : Sound.BLOCK_AZALEA_LEAVES_BREAK, 3f, 0.6f);
                for (Player p : mob.getWorld().getPlayers()) {
                    if (Monsters.fair(p) && monsters.foe(mob, p) && p.getLocation().distanceSquared(mob.getLocation()) < 22 * 22) {
                        Location under = p.getLocation();
                        mark(under, 2.5);
                        later(WIND_UP, () -> blast(under, 2.5, 8));
                    }
                }
            }
            case PHARAOH -> {
                // The ground falls in, step by step, in a line towards whoever he points at.
                Location from = mob.getLocation();
                Vector way = target.getLocation().toVector().subtract(from.toVector());
                double steps = Math.max(1, Math.ceil(way.length() / 3.5));
                mob.getWorld().playSound(from, Sound.BLOCK_SAND_BREAK, 3f, 0.5f);
                for (int i = 1; i <= steps + 1; i++) {
                    Location at = from.clone().add(way.clone().multiply(i / steps));
                    later(i * 4, () -> {
                        mark(at, 2);
                        later(WIND_UP, () -> blast(at, 2, 9));
                    });
                }
            }
            case EMBER -> {
                // Fire all around him, and another under whoever he's after: don't just stand back.
                Location here = mob.getLocation();
                Location there = target.getLocation();
                mob.getWorld().playSound(here, Sound.ENTITY_BLAZE_SHOOT, 3f, 0.5f);
                mark(here, 4.5);
                later(WIND_UP, () -> blast(here, 4.5, 11));
                later(16, () -> {
                    mark(there, 3);
                    later(WIND_UP, () -> blast(there, 3, 11));
                });
            }
        }
    }

    private void later(int ticks, Runnable what) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (mob.isValid() && !mob.isDead()) {
                what.run();
            }
        }, ticks);
    }

    /** Shows where a blow is going to land until it does. */
    private void mark(Location centre, double radius) {
        for (int t = 0; t < WIND_UP; t += 5) {
            later(t, () -> {
                for (int i = 0; i < radius * 9; i++) {
                    double a = i / (radius * 9) * Math.PI * 2;
                    centre.getWorld().spawnParticle(Particle.FLAME, centre.getX() + Math.cos(a) * radius, centre.getY() + 0.2,
                            centre.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
                }
            });
        }
    }

    private void blast(Location at, double radius, double damage) {
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
        Material debris = switch (kind.boss()) {
                case QUEEN -> Material.AZALEA_LEAVES;
                case PHARAOH -> Material.SAND;
                case EMBER -> Material.MAGMA_BLOCK;
                default -> Material.COARSE_DIRT;
            };
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.3, 0), (int) (radius * 30), radius / 2, 0.2, radius / 2,
                debris.createBlockData());
        for (Player p : at.getWorld().getPlayers()) {
            Vector away = p.getLocation().toVector().subtract(at.toVector());
            if (Monsters.fair(p) && monsters.foe(mob, p) && Math.abs(away.getY()) < 3 && Math.hypot(away.getX(), away.getZ()) <= radius) {
                hurt(p, damage, away); // no grace from a bite just before
            }
        }
    }

    private void hurt(Player p, double damage, Vector away) {
        p.setNoDamageTicks(0);
        p.damage(damage, mob);
        if (kind.sting() != null) {
            Stings.sting(p, kind.sting(), plugin);
        }
        p.setVelocity(away.setY(0).add(new Vector(0.01, 0, 0)).normalize().multiply(0.8).setY(0.5));
    }

    private void ring(Location at, double radius, Particle what) {
        for (int i = 0; i < radius * 10; i++) {
            double a = i / (radius * 10) * Math.PI * 2;
            at.getWorld().spawnParticle(what, at.getX() + Math.cos(a) * radius, at.getY() + 0.3, at.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0.02);
        }
    }

    private void line(Vector from, Vector to, Particle what) {
        Vector way = to.clone().subtract(from);
        int steps = Math.max(1, (int) way.length());
        for (int i = 0; i <= steps; i++) {
            Vector at = from.clone().add(way.clone().multiply(i / (double) steps));
            mob.getWorld().spawnParticle(what, at.getX(), at.getY(), at.getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** The boss is dead or gone, and takes its bar, its wards and its helpers along. */
    void end() {
        for (UUID id : watching) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                p.hideBossBar(bar);
            }
        }
        watching.clear();
        dropWards();
        helpers.stream().filter(Mob::isValid).forEach(monsters::remove);
    }
}
