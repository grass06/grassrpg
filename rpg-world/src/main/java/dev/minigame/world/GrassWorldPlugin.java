package dev.minigame.world;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;

/** Makes the world, and tells players where in it they are. */
public final class GrassWorldPlugin extends JavaPlugin implements Listener {

    private static final Title.Times TIMES = Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(2), Duration.ofSeconds(1));

    private final GrassGenerator overworld = new GrassGenerator();
    private final RealmGenerator nether = new NetherGenerator();
    private final RealmGenerator end = new EndGenerator();
    /** The place each player was last told about, and the one they were in a moment ago. */
    private final Map<UUID, String> told = new HashMap<>();
    private final Map<UUID, String> before = new HashMap<>();

    @Override
    public void onEnable() {
        loadClasses();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getServicesManager().register(Country.class, new Country() {
            @Override
            public Optional<String> realm(World world, int x, int z) {
                return world.getGenerator() instanceof RealmGenerator g ? Optional.of(g.realm(world, x, z).name()) : Optional.empty();
            }

            @Override
            public Optional<Lay> lay(World world, int x, int z) {
                return world.getGenerator() instanceof GrassGenerator g ? Optional.of(g.lay(world, x, z)) : Optional.empty();
            }

            @Override
            public List<Place> places(World world, int x, int z, int range) {
                return !(world.getGenerator() instanceof RealmGenerator g) ? List.of() : g.sites(world).near(x, z, range).stream()
                        .map(s -> new Place(s.kind().name(), new int[] {s.x(), s.y(), s.z()}, s.home(), s.chest())).toList();
            }
        }, this, ServicePriority.Normal);
        getServer().getScheduler().runTaskTimer(this, this::look, 40L, 20L);
    }

    /** Land is still being made while the server stops, when the jar is closed already and no more classes can be loaded from it. */
    private void loadClasses() {
        try (JarFile jar = new JarFile(getFile())) {
            for (JarEntry e : Collections.list(jar.entries())) {
                if (e.getName().endsWith(".class")) {
                    Class.forName(e.getName().substring(0, e.getName().length() - 6).replace('/', '.'), true, getClassLoader());
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            getLogger().log(Level.WARNING, "Could not load every class", e);
        }
    }

    /** In bukkit.yml: {@code GrassWorld}, {@code GrassWorld:nether} and {@code GrassWorld:end}. */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return "nether".equals(id) ? nether : "end".equals(id) ? end : overworld;
    }

    @EventHandler
    public void onLoad(WorldLoadEvent e) {
        World w = e.getWorld();
        if (w.getGenerator() == overworld) {
            w.setSpawnLocation(GrassGenerator.spawn(w));
            w.setGameRule(GameRules.RESPAWN_RADIUS, 2);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        told.remove(e.getPlayer().getUniqueId());
        before.remove(e.getPlayer().getUniqueId());
    }

    private void look() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!(p.getWorld().getGenerator() instanceof RealmGenerator g)) {
                continue;
            }
            Location at = p.getLocation();
            Realm realm = g.realm(p.getWorld(), at.getBlockX(), at.getBlockZ());
            if (realm == Realm.ASHLANDS && at.getY() > 60) {
                p.spawnParticle(Particle.ASH, at.clone().add(0, 4, 0), 60, 12, 6, 12, 0);
            }
            String name = realm.name(g.place(p.getWorld(), at.getBlockX(), at.getBlockZ()));
            // Only once they've been there for a second, so walking along a border doesn't flicker.
            boolean stayed = name.equals(before.put(p.getUniqueId(), name));
            if (stayed && !name.equals(told.put(p.getUniqueId(), name))) {
                p.showTitle(Title.title(Component.text(name, NamedTextColor.GOLD), Component.text(realm.mood(), NamedTextColor.GRAY), TIMES));
            }
        }
    }
}
