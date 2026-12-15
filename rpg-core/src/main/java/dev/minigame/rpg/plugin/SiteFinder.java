package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.worldgen.CityBuilder;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.Site;
import dev.minigame.rpg.worldgen.SiteSurvey;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Looks for the nearest land a city fits on, for players who tried to found one where it doesn't. It
 * only looks at land that's loaded, and only for a few milliseconds each tick.
 */
final class SiteFinder {

    private static final int STEP = 12;
    private static final int RANGE = 144;
    /** Milliseconds to spend per tick; looking at one whole city can go over this. */
    private static final long BUDGET = 8;
    /** How near a player has to stand to a place that was found to build exactly there. */
    private static final int NEAR = 10;

    private final Plugin plugin;
    private final CityWorks works;
    private final KingdomService kingdoms;
    private final Set<UUID> searching = new HashSet<>();
    private final Map<UUID, Location> found = new HashMap<>();

    SiteFinder(Plugin plugin, CityWorks works, KingdomService kingdoms) {
        this.plugin = plugin;
        this.works = works;
        this.kingdoms = kingdoms;
    }

    /** Where a player who wants to build here should do it: the place found for them, if they've gone there. */
    Location siteFor(Player player) {
        Location here = player.getLocation();
        Location spot = found.get(player.getUniqueId());
        return spot != null && spot.getWorld() == here.getWorld() && spot.distance(here) <= NEAR ? spot.clone() : here;
    }

    void search(Player player, Kingdom k, String name, boolean capital) {
        found.remove(player.getUniqueId());
        if (!searching.add(player.getUniqueId())) {
            return;
        }
        Location from = player.getLocation();
        List<int[]> spots = new ArrayList<>();
        for (int dx = -RANGE; dx <= RANGE; dx += STEP) {
            for (int dz = -RANGE; dz <= RANGE; dz += STEP) {
                spots.add(new int[] {from.getBlockX() + dx, from.getBlockZ() + dz});
            }
        }
        spots.sort(Comparator.comparingDouble(s -> Math.hypot(s[0] - from.getX(), s[1] - from.getZ())));
        player.sendRichMessage("<gray>Looking for a better place nearby...");
        new BukkitRunnable() {
            private int next;

            @Override
            public void run() {
                long until = System.currentTimeMillis() + BUDGET;
                while (System.currentTimeMillis() < until) {
                    if (!player.isOnline()) {
                        finish();
                        return;
                    }
                    if (next == spots.size()) {
                        finish();
                        player.sendRichMessage("<yellow>There's no place for a city near here. Walk on and try again on wide, "
                                + "open land, away from water and mountains.");
                        return;
                    }
                    int[] s = spots.get(next++);
                    Integer y = fits(k, name, capital, from.getWorld(), s[0], s[1]);
                    if (y != null) {
                        finish();
                        Location spot = new Location(from.getWorld(), s[0] + 0.5, y, s[1] + 0.5);
                        found.put(player.getUniqueId(), spot);
                        player.sendRichMessage("<green>A city fits at <white>" + s[0] + " " + y + " " + s[1] + "</white>, "
                                + QuestDesk.way(player.getLocation(), spot) + ". <gray>Go there and use the command again.");
                        return;
                    }
                }
            }

            private void finish() {
                cancel();
                searching.remove(player.getUniqueId());
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /** The height to stand at for founding a city here, or null if it doesn't fit. */
    private Integer fits(Kingdom k, String name, boolean capital, World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        Site.Surface ground = Site.surface(world, x, z, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES));
        if (ground == null || ground.kind() != SiteSurvey.Kind.GROUND) {
            return null;
        }
        for (Kingdom other : kingdoms.all()) {
            for (City c : other.cities()) {
                if (c.crowds(world.getName(), x, z)) {
                    return null;
                }
            }
        }
        int y = ground.y() + 1;
        City city = City.founded(name, world.getName(), x, y, z);
        CityLayout layout = CityWorks.layout(k, city, capital);
        int rx = layout.reachX(City.MAX_LEVEL) + 8;
        int rz = layout.reachZ(City.MAX_LEVEL) + 8;
        for (int cx = (x - rx) >> 4; cx <= (x + rx) >> 4; cx++) {
            for (int cz = (z - rz) >> 4; cz <= (z + rz) >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    return null;
                }
            }
        }
        CityBuilder builder = works.scout(k, city, layout, world);
        if (builder.checkCastle() != null) {
            return null;
        }
        builder.prepare(City.MAX_LEVEL);
        return builder.checkAll() == null ? y : null;
    }
}
