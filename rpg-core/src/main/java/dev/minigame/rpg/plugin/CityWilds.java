package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.monster.Scaling;
import dev.minigame.rpg.monster.Wilds;
import dev.minigame.rpg.worldgen.CityLayout;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/** The wilds grow more dangerous the further they are from any city and from where newcomers arrive. */
final class CityWilds implements Wilds {

    /** Monsters keep this far from a city's outermost buildings. */
    private static final int MARGIN = 8;
    /** Caves this far under a city's castle are wild again. */
    private static final int CELLAR = 12;
    private static final int SPAWN_PEACE = 60;
    private static final int LAIR_FROM_CITY = 110;
    private static final int LAIR_FROM_SPAWN = 130;
    private static final int LAIR_FROM_CLAIM = 3;

    /** A city and how far it reaches from its castle. */
    private record Zone(City city, int rx, int rz, boolean natural) {
        double distance(String world, double x, double z) {
            return !city.world().equals(world) ? Double.MAX_VALUE
                    : Math.hypot(Math.max(0, Math.abs(x - city.x()) - rx), Math.max(0, Math.abs(z - city.z()) - rz));
        }
    }

    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final SpawnZone spawn;
    private final int blocksPerLevel;
    private List<Zone> zones = List.of();

    CityWilds(KingdomService kingdoms, ClaimMap claims, SpawnZone spawn, int blocksPerLevel) {
        this.kingdoms = kingdoms;
        this.claims = claims;
        this.spawn = spawn;
        this.blocksPerLevel = Math.max(5, blocksPerLevel);
        refresh();
    }

    /** Takes note of new and grown cities; run every few seconds. */
    void refresh() {
        List<Zone> now = new ArrayList<>();
        for (Kingdom k : kingdoms.all()) {
            for (City c : k.cities()) {
                Zone known = zones.stream().filter(z -> z.city.equals(c)).findFirst().orElse(null);
                if (known == null) {
                    CityLayout layout = CityWorks.layout(k, c);
                    known = new Zone(c, layout.reachX(c.level()), layout.reachZ(c.level()), k.natural());
                }
                now.add(known);
            }
        }
        zones = now;
    }

    private double toCity(Location at, boolean anyones) {
        double best = Double.MAX_VALUE;
        for (Zone z : zones) {
            if (z.natural && !anyones) {
                continue;
            }
            best = Math.min(best, z.distance(at.getWorld().getName(), at.getX(), at.getZ()));
        }
        return best;
    }

    private static double toSpawn(Location at) {
        Location spawn = at.getWorld().getSpawnLocation();
        return Math.hypot(at.getX() - spawn.getX(), at.getZ() - spawn.getZ());
    }

    @Override
    public int level(Location at) {
        World.Environment where = at.getWorld().getEnvironment();
        if (where == World.Environment.THE_END) {
            return 40;
        }
        if (where == World.Environment.NETHER) {
            return Scaling.clamp(15 + (int) (Math.hypot(at.getX(), at.getZ()) / blocksPerLevel));
        }
        // Kingdoms that were always there lie everywhere, and don't tame the land around them.
        int level = Scaling.level(Math.min(toCity(at, false), toSpawn(at) - SPAWN_PEACE), blocksPerLevel);
        return Scaling.clamp(level + (at.getY() < 0 ? 5 : at.getY() < 40 ? 2 : 0));
    }

    @Override
    public boolean inCity(Location at) {
        if (at.getY() >= at.getWorld().getSpawnLocation().getY() - CELLAR
                && spawn.guards(new ChunkPos(at.getWorld().getName(), at.getBlockX() >> 4, at.getBlockZ() >> 4))) {
            return true;
        }
        for (Zone z : zones) {
            if (at.getY() >= z.city.y() - CELLAR && z.distance(at.getWorld().getName(), at.getX(), at.getZ()) <= MARGIN) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean wilderness(Location at) {
        if (toCity(at, true) < LAIR_FROM_CITY || toSpawn(at) < LAIR_FROM_SPAWN) {
            return false;
        }
        int cx = at.getBlockX() >> 4;
        int cz = at.getBlockZ() >> 4;
        for (int dx = -LAIR_FROM_CLAIM; dx <= LAIR_FROM_CLAIM; dx++) {
            for (int dz = -LAIR_FROM_CLAIM; dz <= LAIR_FROM_CLAIM; dz++) {
                if (claims.isClaimed(new ChunkPos(at.getWorld().getName(), cx + dx, cz + dz))) {
                    return false;
                }
            }
        }
        return true;
    }
}
