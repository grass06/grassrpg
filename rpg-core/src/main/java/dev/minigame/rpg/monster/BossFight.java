package dev.minigame.rpg.monster;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * What makes a boss more than a big monster: a health bar for everyone near, helpers called in at two
 * thirds and one third of its health, and a special attack that can be seen coming and stepped out of.
 */
final class BossFight {

    private static final int BAR_RANGE = 48;
    private static final int WIND_UP = 30;

    private final Monsters monsters;
    private final Plugin plugin;
    private final Mob mob;
    private final MonsterKind kind;
    private final BossBar bar;
    private final Set<UUID> watching = new HashSet<>();
    private final List<Mob> helpers = new ArrayList<>();
    private final Random rng = new Random();
    private int tick;
    private int calls;
    private int nextSpecial = 100;

    BossFight(Monsters monsters, Plugin plugin, Mob mob, MonsterKind kind) {
        this.monsters = monsters;
        this.plugin = plugin;
        this.mob = mob;
        this.kind = kind;
        this.bar = BossBar.bossBar(Component.text(monsters.called(mob, kind) + " - level " + monsters.level(mob), NamedTextColor.GOLD), 1f,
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
        if (tick % 10 != 0) {
            return;
        }
        double part = mob.getHealth() / mob.getAttribute(Attribute.MAX_HEALTH).getValue();
        bar.progress((float) Math.max(0, Math.min(1, part)));
        showBar();
        if (part < 0.67 && calls == 0 || part < 0.34 && calls == 1) {
            calls++;
            callHelp();
        }
        if (tick >= nextSpecial && mob.getTarget() instanceof Player p && p.getWorld() == mob.getWorld()
                && p.getLocation().distanceSquared(mob.getLocation()) < 22 * 22) {
            nextSpecial = tick + (part < 0.34 ? 100 : 160);
            special(p);
        }
    }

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
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, calls - 1, false, false));
            return;
        }
        List<MonsterKind> who = switch (kind.boss()) {
            case KING -> List.of(MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER, MonsterKind.BANDIT);
            case ALPHA -> List.of(MonsterKind.DIRE_WOLF, MonsterKind.DIRE_WOLF, MonsterKind.DIRE_WOLF);
            case QUEEN -> List.of(MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER, MonsterKind.ELF_ARCHER);
            case PHARAOH -> List.of(MonsterKind.MUMMY, MonsterKind.MUMMY, MonsterKind.SCORPION);
            case EMBER -> List.of(MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.EMBER_CULTIST);
            case CAPTAIN -> List.of(MonsterKind.SOLDIER, MonsterKind.LONGBOWMAN);
            case CROWN -> List.of(MonsterKind.KNIGHT, MonsterKind.KNIGHT, MonsterKind.LONGBOWMAN);
            case GIANT -> List.of();
        };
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
                p.setNoDamageTicks(0); // or a bite just before would be a shield against it
                p.damage(damage, mob);
                if (kind.sting() != null) {
                    Stings.sting(p, kind.sting(), plugin);
                }
                p.setVelocity(away.setY(0).add(new Vector(0.01, 0, 0)).normalize().multiply(0.8).setY(0.5));
            }
        }
    }

    /** The boss is dead or gone, and takes its bar and its helpers along. */
    void end() {
        for (UUID id : watching) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) {
                p.hideBossBar(bar);
            }
        }
        watching.clear();
        helpers.stream().filter(Mob::isValid).forEach(monsters::remove);
    }
}
