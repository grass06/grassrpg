package dev.minigame.rpg.plugin;

import dev.minigame.rpg.profile.ProfileRepository;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.persistence.SqliteProfileRepository;
import dev.minigame.rpg.skill.StandardXpCurve;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Core plugin: owns the profile store and service, wires them to Bukkit's lifecycle (load on join,
 * save-and-evict on quit, periodic autosave), and registers the {@code /rpg} command. Future RPG
 * feature plugins depend on this one and reach the services through {@link #profiles()}.
 */
public final class RpgCorePlugin extends JavaPlugin implements Listener {

    private static final long AUTOSAVE_TICKS = 20L * 60L * 5L; // every 5 minutes

    private final XpCurve xpCurve = new StandardXpCurve();
    private ProfileRepository repository;
    private ProfileService profiles;
    private BukkitTask autosaveTask;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Could not create the data folder; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Path db = getDataFolder().toPath().resolve("rpg.db");
        try {
            repository = new SqliteProfileRepository(db);
        } catch (RuntimeException e) {
            getLogger().severe("Could not open the profile database: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        profiles = new ProfileService(repository);

        getServer().getPluginManager().registerEvents(this, this);
        // In case of a /reload with players already online.
        for (Player p : getServer().getOnlinePlayers()) {
            profiles.load(p.getUniqueId(), p.getName());
        }

        RpgCommand command = new RpgCommand(this, profiles, xpCurve);
        var rpg = getCommand("rpg");
        if (rpg != null) {
            rpg.setExecutor(command);
            rpg.setTabCompleter(command);
        }

        autosaveTask = getServer().getScheduler()
                .runTaskTimerAsynchronously(this, profiles::saveAll, AUTOSAVE_TICKS, AUTOSAVE_TICKS);

        getLogger().info("GrassRPG core enabled.");
    }

    @Override
    public void onDisable() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
        }
        if (profiles != null) {
            profiles.saveAll();
        }
        if (repository != null) {
            repository.close();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        // Load off the main thread so disk I/O never stalls the server.
        getServer().getScheduler().runTaskAsynchronously(this,
                () -> profiles.load(p.getUniqueId(), p.getName()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        getServer().getScheduler().runTaskAsynchronously(this, () -> profiles.unload(id));
    }

    public ProfileService profiles() {
        return profiles;
    }

    public XpCurve xpCurve() {
        return xpCurve;
    }
}
