package dev.minigame.rpg.plugin;

import dev.minigame.rpg.crown.Highway;
import dev.minigame.rpg.crown.Highway.Cell;
import dev.minigame.rpg.crown.Highway.Stone;
import dev.minigame.rpg.crown.Highway.Town;
import dev.minigame.rpg.crown.Lay;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.Site;
import dev.minigame.rpg.worldgen.Site.Surface;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Lays the roads between the cities of kingdoms that were always there, once all of a kingdom's cities
 * stand: each stretch when its chunk is loaded, which is before anybody gets to see it, and only once.
 */
final class Roadworks {

    /** How often {@link #tick} should run. */
    static final int PERIOD = 2;
    private static final int CHUNKS_PER_RUN = 2;
    /** Cut this deep into a hill at most, and fill in this much. */
    private static final int MAX_CUT = 8;
    private static final int MAX_FILL = 10;
    private static final int TREE_HEIGHT = 16;

    private final Plugin plugin;
    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final SpawnZone spawn;
    private final Crowns crowns;
    private final NamespacedKey doneKey;
    private final Set<UUID> planned = new HashSet<>();
    private final Map<ChunkPos, Map<Cell, Stone>> todo = new HashMap<>();
    private int runs;

    Roadworks(Plugin plugin, KingdomService kingdoms, ClaimMap claims, SpawnZone spawn, Crowns crowns) {
        this.plugin = plugin;
        this.kingdoms = kingdoms;
        this.claims = claims;
        this.spawn = spawn;
        this.crowns = crowns;
        this.doneKey = new NamespacedKey(plugin, "road");
    }

    void tick() {
        if (runs++ % 100 == 0) {
            kingdoms.all().stream().filter(k -> k.natural() && !planned.contains(k.id()) && crowns.complete(k)).findFirst().ifPresent(this::plan);
        }
        if (runs % 5 != 0 && todo.isEmpty()) {
            return;
        }
        int done = 0;
        for (Iterator<Map.Entry<ChunkPos, Map<Cell, Stone>>> i = todo.entrySet().iterator(); i.hasNext() && done < CHUNKS_PER_RUN; ) {
            var e = i.next();
            World world = Bukkit.getWorld(e.getKey().world());
            if (world == null || !world.isChunkLoaded(e.getKey().x(), e.getKey().z())) {
                continue;
            }
            i.remove();
            Chunk chunk = world.getChunkAt(e.getKey().x(), e.getKey().z());
            if (chunk.getPersistentDataContainer().has(doneKey)) {
                continue;
            }
            chunk.getPersistentDataContainer().set(doneKey, PersistentDataType.BOOLEAN, true);
            if (free(e.getKey())) {
                e.getValue().forEach((c, s) -> lay(world, c, s));
                done++;
            }
        }
    }

    /** Works out a kingdom's roads off the main thread. */
    private void plan(Kingdom k) {
        planned.add(k.id());
        City seat = k.capital().orElseThrow();
        World world = Bukkit.getWorld(seat.world());
        Lay lay = world == null ? null : crowns.lay(world);
        if (lay == null) {
            return;
        }
        List<Town> towns = k.cities().stream().map(c -> {
            CityLayout layout = CityWorks.layout(k, c);
            return new Town(c.x(), c.z(), layout.reachX(c.level()), layout.reachZ(c.level()));
        }).toList();
        CompletableFuture.supplyAsync(() -> Highway.build(towns, lay)).whenCompleteAsync((road, e) -> {
            if (e != null) {
                plugin.getLogger().log(Level.SEVERE, "Could not plan the roads of " + k.name(), e);
                return;
            }
            road.forEach((c, s) -> todo.computeIfAbsent(new ChunkPos(seat.world(), c.x() >> 4, c.z() >> 4), n -> new HashMap<>()).put(c, s));
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /** True unless the land is a player kingdom's, or near spawn. */
    private boolean free(ChunkPos c) {
        Optional<UUID> owner = claims.owner(c);
        return (owner.isEmpty() || Kingdom.isNatural(owner.get())) && !spawn.guards(c);
    }

    private static void lay(World world, Cell c, Stone s) {
        int x = c.x();
        int z = c.z();
        Surface ground = Site.surface(world, x, z, s.y());
        if (ground == null || ground.kind() != Kind.GROUND && ground.kind() != Kind.LIQUID || ground.y() - s.y() > MAX_CUT) {
            return; // somebody's building, or a cliff
        }
        int top = ground.y();
        if (s.lamp()) {
            if (ground.kind() == Kind.GROUND && Math.abs(top - s.y()) <= 2) {
                clear(world, x, z, top + 1);
                world.getBlockAt(x, top + 1, z).setType(Material.SPRUCE_FENCE, false);
                world.getBlockAt(x, top + 2, z).setType(Material.SPRUCE_FENCE, false);
                world.getBlockAt(x, top + 3, z).setType(Material.LANTERN, false);
            }
            return;
        }
        boolean bridge = s.bridge() || ground.kind() == Kind.LIQUID || s.y() - top > MAX_FILL;
        clear(world, x, z, Math.max(top, s.y()) + 1);
        for (int y = top; y > s.y(); y--) {
            world.getBlockAt(x, y, z).setType(Material.AIR, false);
        }
        Block surface = world.getBlockAt(x, s.y(), z);
        if (bridge && s.y() > top) {
            surface.setType(Material.SPRUCE_PLANKS, false);
            if (s.edge()) {
                surface.getRelative(0, 1, 0).setType(Material.STRIPPED_SPRUCE_LOG, false);
            }
            return;
        }
        for (int y = Math.min(top, s.y() - 1); y < s.y(); y++) {
            Block under = world.getBlockAt(x, y, z);
            if (y > top || !under.isSolid() || under.getType() == Material.GRASS_BLOCK) {
                under.setType(Material.DIRT, false);
            }
        }
        surface.setType(switch (Math.floorMod((x * 73856093 ^ z * 19349663) >> 3, 8)) {
            case 0, 1 -> Material.GRAVEL;
            case 2 -> Material.COARSE_DIRT;
            case 3 -> Material.COBBLESTONE;
            default -> Material.DIRT_PATH;
        }, false);
    }

    /** Fells whatever grows there from this height up. */
    private static void clear(World world, int x, int z, int from) {
        for (int y = from; y < from + TREE_HEIGHT; y++) {
            Block b = world.getBlockAt(x, y, z);
            Kind kind = Site.kindOf(b);
            if (kind == Kind.TREE || kind == Kind.PLANT) {
                b.setType(Material.AIR, kind == Kind.TREE); // telling its neighbours, so the rest of the crown decays
            } else if (kind != Kind.AIR) {
                return;
            }
        }
    }
}
