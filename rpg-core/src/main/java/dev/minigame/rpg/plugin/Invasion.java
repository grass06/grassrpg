package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.Monsters;
import dev.minigame.rpg.monster.Places;
import dev.minigame.rpg.season.FestivalItems;
import dev.minigame.rpg.season.Horde;
import dev.minigame.rpg.season.Season;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * A season's horde marching on a city: three waves from one side, the last led by a boss. Whoever
 * fights it shares tokens and coin if the city holds. Nobody is made to: if nobody comes, or it drags
 * on too long, the horde turns away and leaves nothing broken behind.
 */
final class Invasion {

    /** How near a city counts as defending it. */
    static final int NEAR = 100;
    private static final int FAR = 34;
    private static final int GIVE_UP_SECONDS = 15 * 60;
    private static final int UNWATCHED_SECONDS = 150;
    private static final int BREATHER = 6;

    private final Server server;
    private final Monsters monsters;
    private final Fighter fighters;
    private final Season.Time time;
    final City city;
    final Location centre;
    private final Location gate;
    private final int level;
    private final BossBar bar;
    private final Set<UUID> invaders = new HashSet<>();
    private final List<Mob> alive = new ArrayList<>();
    private final Set<UUID> fought = new HashSet<>();
    private final Set<UUID> watching = new HashSet<>();
    private int wave;
    private int waveSize;
    private int seconds;
    private int unwatched;
    private int pause = BREATHER;
    private boolean over;

    private Invasion(Server server, Monsters monsters, Fighter fighters, Season.Time time, City city, Location centre, Location gate, int level) {
        this.server = server;
        this.monsters = monsters;
        this.fighters = fighters;
        this.time = time;
        this.city = city;
        this.centre = centre;
        this.gate = gate;
        this.level = level;
        this.bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
    }

    /** A horde for this city, or null if there's nowhere near it to come from. */
    static Invasion at(Server server, Monsters monsters, Fighter fighters, Season.Time time, City city, Random rng) {
        World w = server.getWorld(city.world());
        if (w == null) {
            return null;
        }
        Location centre = new Location(w, city.x() + 0.5, city.y(), city.z() + 0.5);
        double turn = rng.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 8; i++) {
            double a = turn + i * Math.PI / 4;
            int x = (int) Math.floor(centre.getX() + Math.cos(a) * FAR);
            int z = (int) Math.floor(centre.getZ() + Math.sin(a) * FAR);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Location gate = Places.standing(new Location(w, x, w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1, z));
            if (gate != null && !gate.getBlock().isLiquid()) {
                int strength = 3;
                int n = 0;
                for (Player p : defenders(w, centre)) {
                    strength += fighters.best(p);
                    n++;
                }
                int lvl = n == 0 ? 5 : Math.max(3, (strength - 3) / n);
                return new Invasion(server, monsters, fighters, time, city, centre, gate, lvl);
            }
        }
        return null;
    }

    private static List<Player> defenders(World w, Location centre) {
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if ((p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) && !p.isDead()
                    && p.getLocation().distanceSquared(centre) < NEAR * NEAR) {
                out.add(p);
            }
        }
        return out;
    }

    void begin() {
        Season s = time.season();
        server.broadcast(Component.text(s.symbol() + " A " + s.festival() + " horde marches on " + city.name() + " (" + city.x() + ", "
                + city.z() + ")! " + s.story() + " Defend it for " + s.token() + "s and coin.", NamedTextColor.AQUA));
        for (Player p : centre.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(centre) < NEAR * NEAR) {
                p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 1f, 1f);
            }
        }
    }

    boolean over() {
        return over;
    }

    boolean invader(UUID id) {
        return invaders.contains(id);
    }

    void foughtBy(Player p) {
        fought.add(p.getUniqueId());
    }

    /** Runs every second. */
    void tick() {
        if (over) {
            return;
        }
        seconds++;
        alive.removeIf(m -> !m.isValid() || m.isDead());
        List<Player> near = defenders(centre.getWorld(), centre);
        unwatched = near.isEmpty() ? unwatched + 1 : 0;
        if (seconds > GIVE_UP_SECONDS || unwatched > UNWATCHED_SECONDS) {
            retreat();
            return;
        }
        if (alive.isEmpty()) {
            if (wave >= Horde.WAVES) {
                victory();
                return;
            }
            if (--pause <= 0) {
                send(Math.max(1, near.size()));
                pause = BREATHER;
            }
        } else if (seconds % 3 == 0) {
            march();
        }
        showBar(near);
    }

    private void send(int defenders) {
        wave++;
        List<MonsterKind> who = Horde.wave(time.season(), wave, defenders);
        Random rng = new Random();
        for (MonsterKind k : who) {
            Location spot = Places.standing(gate.clone().add(rng.nextInt(7) - 3, 0, rng.nextInt(7) - 3));
            Mob m = monsters.spawn(k, spot == null ? gate : spot, k.isBoss() ? level + 2 : level);
            alive.add(m);
            invaders.add(m.getUniqueId());
        }
        waveSize = alive.size();
        boolean last = wave == Horde.WAVES;
        Component line = Component.text(time.season().symbol() + " " + (last ? "The last wave comes, led by "
                + time.season().boss().displayName() + "!" : "Wave " + wave + " of " + Horde.WAVES + " reaches " + city.name() + "!"),
                last ? NamedTextColor.GOLD : NamedTextColor.AQUA);
        for (Player p : centre.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(centre) < (NEAR + 40) * (NEAR + 40)) {
                p.sendMessage(line);
                p.playSound(p.getLocation(), last ? Sound.ENTITY_WITHER_SPAWN : Sound.EVENT_RAID_HORN, 0.8f, 1f);
            }
        }
    }

    /** Those not fighting anyone walk on into the city. */
    private void march() {
        for (Mob m : alive) {
            if (!(m.getTarget() instanceof Player) && m.getLocation().distanceSquared(centre) > 8 * 8) {
                m.getPathfinder().moveTo(centre, 1.0);
            }
        }
    }

    private void showBar(List<Player> near) {
        bar.name(Component.text(time.season().symbol() + " " + city.name() + " under attack: wave " + Math.max(1, wave) + " of "
                + Horde.WAVES + (alive.isEmpty() ? ", more coming" : ", " + alive.size() + " left"), NamedTextColor.AQUA));
        bar.progress(waveSize == 0 ? 1f : Math.max(0f, Math.min(1f, alive.size() / (float) waveSize)));
        Set<UUID> now = new HashSet<>();
        for (Player p : centre.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(centre) < (NEAR + 40) * (NEAR + 40)) {
                now.add(p.getUniqueId());
                if (watching.add(p.getUniqueId())) {
                    p.showBossBar(bar);
                }
            }
        }
        hideFrom(watching.stream().filter(id -> !now.contains(id)).toList());
        watching.retainAll(now);
    }

    private void hideFrom(Iterable<UUID> who) {
        for (UUID id : who) {
            Player p = server.getPlayer(id);
            if (p != null) {
                p.hideBossBar(bar);
            }
        }
    }

    private void victory() {
        over = true;
        Money coins = Money.ofCopper(Horde.coins(level));
        List<String> names = new ArrayList<>();
        for (UUID id : fought) {
            Player p = server.getPlayer(id);
            if (p == null) {
                continue;
            }
            names.add(p.getName());
            fighters.profile(p).purse().deposit(coins);
            p.getInventory().addItem(FestivalItems.tokens(time, Horde.TOKENS)).values()
                    .forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
            p.sendRichMessage("<gold>" + city.name() + " is saved! <yellow>+" + coins + "<gold> and <aqua>" + Horde.TOKENS + " "
                    + time.season().token() + "s<gold>.");
        }
        server.broadcast(Component.text(time.season().symbol() + " " + city.name() + " held against the horde"
                + (names.isEmpty() ? "." : ", thanks to " + String.join(", ", names) + "."), NamedTextColor.GOLD));
        for (int i = 0; i < 5; i++) {
            Location at = centre.clone().add(i * 3 - 6, 2, (i % 2) * 4 - 2);
            centre.getWorld().spawn(at, Firework.class, f -> {
                var meta = f.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                        .withColor(Color.AQUA, Color.WHITE).withFade(Color.YELLOW).flicker(true).build());
                meta.setPower(1);
                f.setFireworkMeta(meta);
            });
        }
        end();
    }

    private void retreat() {
        over = true;
        for (Mob m : alive) {
            if (m.isValid()) {
                monsters.remove(m);
            }
        }
        server.broadcast(Component.text(time.season().symbol() + " The horde turns away from " + city.name() + ".", NamedTextColor.GRAY));
        end();
    }

    /** Stopped from outside: the server is going down, or an admin called it off. */
    void stop() {
        if (!over) {
            retreat();
        }
    }

    private void end() {
        hideFrom(watching);
        watching.clear();
        alive.clear();
    }
}
