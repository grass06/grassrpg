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
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Makes the world, and tells players where in it they are. */
public final class GrassWorldPlugin extends JavaPlugin implements Listener {

    private static final Title.Times TIMES = Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(2), Duration.ofSeconds(1));

    private final GrassGenerator generator = new GrassGenerator();
    /** The place each player was last told about, and the one they were in a moment ago. */
    private final Map<UUID, String> told = new HashMap<>();
    private final Map<UUID, String> before = new HashMap<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::look, 40L, 20L);
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return generator;
    }

    @EventHandler
    public void onLoad(WorldLoadEvent e) {
        World w = e.getWorld();
        if (w.getGenerator() == generator) {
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
            if (p.getWorld().getGenerator() != generator) {
                continue;
            }
            Location at = p.getLocation();
            Land land = generator.land(p.getWorld());
            Realm realm = land.realmAt(at.getBlockX(), at.getBlockZ());
            if (realm == Realm.ASHLANDS && at.getY() > 60) {
                p.spawnParticle(Particle.ASH, at.clone().add(0, 4, 0), 60, 12, 6, 12, 0);
            }
            String name = realm.name(land.placeAt(at.getBlockX(), at.getBlockZ()));
            // Only once they've been there for a second, so walking along a border doesn't flicker.
            boolean stayed = name.equals(before.put(p.getUniqueId(), name));
            if (stayed && !name.equals(told.put(p.getUniqueId(), name))) {
                p.showTitle(Title.title(Component.text(name, NamedTextColor.GOLD), Component.text(realm.mood(), NamedTextColor.GRAY), TIMES));
            }
        }
    }
}
