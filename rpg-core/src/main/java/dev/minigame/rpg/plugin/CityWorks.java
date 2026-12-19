package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.worldgen.CityBuilder;
import dev.minigame.rpg.worldgen.CityBuilder.Blocked;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.KingdomGenerator;
import dev.minigame.rpg.worldgen.Palettes;
import dev.minigame.rpg.worldgen.Style;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * The kingdoms' builders. Cities go up a few blocks of street and one building at a time, so players
 * can watch and the server never stalls. Every part that stands is recorded on its {@link City}, and
 * parts that couldn't be built (steep ground, someone else's land) are picked up the next time work
 * starts there.
 */
public final class CityWorks {

    private static final int PAVED_PER_TICK = 40;
    private static final int TICKS_PER_PART = 8;
    /** The same for kingdoms that were always there, whose cities should stand before anybody sees them. */
    private static final int PAVED_PER_TICK_NATURAL = 160;
    private static final int TICKS_PER_PART_NATURAL = 1;
    /** Land claimed outside the city wall, where the avenues run out. */
    private static final int OUTSKIRTS = 16;

    private static final class Job {
        final UUID kingdom;
        final String city;
        /** Null until the work has been planned. */
        Deque<Map.Entry<CityLayout.Cell, Integer>> streets;
        Deque<Integer> parts;
        CityBuilder builder;
        boolean wallChecked;
        int built;
        final List<Blocked> blocked = new ArrayList<>();
        int wait;
        /** The city grew while its builders were busy; go round once more. */
        boolean again;
        /** Keeps the city's land loaded while they're at work. */
        Holding land;

        Job(UUID kingdom, String city) {
            this.kingdom = kingdom;
            this.city = city;
        }
    }

    /** The maps of the cities asked about last; they never change. */
    private static final Map<String, CityLayout> LAYOUTS = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CityLayout> eldest) {
            return size() > 96;
        }
    };

    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final SpawnZone spawn;
    private final Plugin plugin;
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    /** Where the unfinished work is noted. */
    private Path file;

    public CityWorks(Plugin plugin, KingdomService kingdoms, ClaimMap claims, SpawnZone spawn) {
        this.plugin = plugin;
        this.spawn = spawn;
        this.kingdoms = kingdoms;
        this.claims = claims;
    }

    /** The kingdom's own id seeds its look, so its cities keep the same style as they grow. */
    private static long seed(Kingdom k) {
        return k.id().getMostSignificantBits();
    }

    public static Style style(Kingdom k) {
        return Style.of(Palettes.forSeed(seed(k)));
    }

    /** The map of a city, which needn't have been founded yet. */
    public static CityLayout layout(Kingdom k, City c, boolean capital) {
        String key = k.id() + " " + capital + " " + c.x() + " " + c.z() + " " + c.oldCastle() + " " + c.districts() + " " + c.plan();
        synchronized (LAYOUTS) {
            return LAYOUTS.computeIfAbsent(key, n -> KingdomGenerator.layout(seed(k), capital, c.x(), c.z(), c.oldCastle(), c.districts(), c.plan()));
        }
    }

    /** The map of one of the kingdom's cities. */
    public static CityLayout layout(Kingdom k, City c) {
        return layout(k, c, k.capital().filter(cap -> cap.name().equalsIgnoreCase(c.name())).isPresent());
    }

    public CityBuilder builder(Kingdom k, City c, CityLayout layout, World world) {
        return new CityBuilder(world, c.x(), c.y(), c.z(), layout, style(k),
                (cx, cz) -> claims.owner(new ChunkPos(c.world(), cx, cz)).filter(k.id()::equals).isPresent(),
                c.built());
    }

    /** A builder for a city that isn't founded yet, which may use any land that's free. */
    public CityBuilder scout(Kingdom k, City c, CityLayout layout, World world) {
        return new CityBuilder(world, c.x(), c.y(), c.z(), layout, style(k),
                (cx, cz) -> claims.owner(new ChunkPos(c.world(), cx, cz)).filter(o -> !o.equals(k.id())).isEmpty()
                        && !spawn.reserves(new ChunkPos(c.world(), cx, cz)), Map.of()).cautious();
    }

    /**
     * Claims the land a fully grown city here needs, so it never gets holes where nobody thought to
     * claim. Land of other kingdoms is left alone.
     */
    public void claimFor(Kingdom k, City c, CityLayout layout) {
        for (ChunkPos chunk : landOf(c, layout)) {
            if (!claims.isClaimed(chunk) && !spawn.reserves(chunk)) {
                claims.claim(chunk, k.id());
            }
        }
    }

    /** The chunks a city has to itself, whether or not it has grown into them yet. */
    private static Set<ChunkPos> landOf(City c, CityLayout layout) {
        Set<ChunkPos> land = new HashSet<>();
        int rx = layout.reachX(CityLayout.WALL_LEVEL) + OUTSKIRTS;
        int rz = layout.reachZ(CityLayout.WALL_LEVEL) + OUTSKIRTS;
        for (int cx = (c.x() - rx) >> 4; cx <= (c.x() + rx) >> 4; cx++) {
            for (int cz = (c.z() - rz) >> 4; cz <= (c.z() + rz) >> 4; cz++) {
                land.add(new ChunkPos(c.world(), cx, cz));
            }
        }
        return land;
    }

    /** How many chunks the kingdom holds besides its cities' land; these count towards its {@code ClaimLimit}. */
    public int outerClaims(Kingdom k) {
        Set<ChunkPos> outer = new HashSet<>(claims.claimsOf(k.id()));
        for (City c : k.cities()) {
            outer.removeAll(landOf(c, layout(k, c)));
        }
        return outer.size();
    }

    public boolean busy(Kingdom k, City c) {
        return jobs.containsKey(key(k.id(), c.name()));
    }

    /** Sends the builders to a city to put up everything it should have by now. */
    public void start(Kingdom k, City c) {
        Job job = jobs.get(key(k.id(), c.name()));
        if (job != null) {
            job.again = true;
        } else {
            jobs.put(key(k.id(), c.name()), new Job(k.id(), c.name()));
            remember();
        }
    }

    /** The same with everything already worked out, for a city that has just been founded. */
    void start(Kingdom k, City c, CityBuilder prepared, Holding land) {
        Job job = new Job(k.id(), c.name());
        job.land = land;
        plan(job, prepared);
        jobs.put(key(k.id(), c.name()), job);
        remember();
    }

    private static void plan(Job job, CityBuilder builder) {
        job.builder = builder;
        job.streets = new ArrayDeque<>(builder.streets().entrySet());
        job.parts = new ArrayDeque<>(builder.missing());
        job.wallChecked = false;
    }

    /** Loads the land of a city and keeps it loaded. */
    Holding hold(City c, CityLayout layout, World world) {
        return new Holding(plugin, world, landOf(c, layout));
    }

    private static String key(UUID kingdom, String city) {
        return kingdom + "/" + city.toLowerCase(Locale.ROOT);
    }

    /** Writes down which cities are still being worked on, for after a restart or a crash. */
    private void remember() {
        if (file == null) {
            return;
        }
        try {
            if (jobs.isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                Files.write(file, jobs.values().stream().map(j -> j.kingdom + "/" + j.city).toList());
            }
        } catch (IOException e) {
            Bukkit.getLogger().log(Level.WARNING, "Could not note the unfinished cities", e);
        }
    }

    /** Sends the builders back to whatever they were doing when the server stopped. */
    void resume(Path from) {
        file = from;
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                String[] parts = line.split("/", 2);
                if (parts.length == 2) {
                    kingdoms.byId(UUID.fromString(parts[0])).ifPresent(k -> k.city(parts[1]).ifPresent(c -> start(k, c)));
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            Bukkit.getLogger().log(Level.WARNING, "Could not read the unfinished cities", e);
        }
    }

    /** Runs every tick. */
    public void tick() {
        boolean done = jobs.values().removeIf(job -> {
            boolean over;
            try {
                over = step(job);
            } catch (RuntimeException e) {
                Bukkit.getLogger().log(Level.SEVERE, "Building the city of " + job.city + " failed", e);
                over = true;
            }
            if (over && job.land != null) {
                job.land.release();
            }
            return over;
        });
        if (done) {
            remember();
        }
    }

    /** Does a tick's work; true when the job is over. */
    private boolean step(Job job) {
        if (job.wait-- > 0) {
            return false;
        }
        Kingdom k = kingdoms.byId(job.kingdom).orElse(null);
        City city = k == null ? null : k.city(job.city).orElse(null);
        World world = city == null ? null : Bukkit.getWorld(city.world());
        if (world == null) {
            return true; // the kingdom was disbanded, or its world unloaded
        }
        if (job.streets == null) {
            CityLayout layout = layout(k, city);
            if (job.land == null) {
                job.land = hold(city, layout, world);
            }
            if (!job.land.ready()) {
                return false;
            }
            claimFor(k, city, layout);
            CityBuilder builder = builder(k, city, layout, world);
            builder.prepare(city.level());
            plan(job, builder);
            return false;
        }
        CityBuilder builder = job.builder;
        if (!job.streets.isEmpty()) {
            for (int i = 0; i < (k.natural() ? PAVED_PER_TICK_NATURAL : PAVED_PER_TICK) && !job.streets.isEmpty(); i++) {
                var spot = job.streets.poll();
                builder.pave(spot.getKey(), spot.getValue());
            }
            return false;
        }
        Integer part = job.parts.poll();
        if (part != null) {
            if (part >= CityBuilder.WALL_PARTS && !job.wallChecked) {
                job.wallChecked = true;
                Blocked b = builder.checkWall();
                if (b != null) {
                    job.blocked.add(new Blocked("the city wall can't go up yet: " + b.reason(), b.x(), b.z()));
                    job.parts.clear(); // only the wall is left, and half a wall is worse than none
                    return false;
                }
            }
            CityBuilder.Outcome outcome = builder.build(part);
            if (!outcome.built()) {
                job.blocked.add(outcome.blocked());
                return false;
            }
            k.markBuilt(city.name(), part, outcome.floorY());
            job.built++;
            job.wait = k.natural() ? TICKS_PER_PART_NATURAL : TICKS_PER_PART;
            Location at = builder.centre(part, outcome.floorY());
            world.spawnParticle(Particle.CLOUD, at, 60, 4, 2, 4, 0.02);
            world.playSound(at, Sound.BLOCK_WOOD_PLACE, 2f, 0.8f);
            return false;
        }
        if (job.again) {
            job.again = false;
            job.streets = null;
            job.blocked.clear();
            return false;
        }
        report(k, city, job);
        return true;
    }

    private static void report(Kingdom k, City city, Job job) {
        StringBuilder line = new StringBuilder("<gold>The builders are done in <white>" + city.name() + "</white>: "
                + job.built + " new " + (job.built == 1 ? "part" : "parts") + " of the city.");
        if (!job.blocked.isEmpty()) {
            Blocked b = job.blocked.get(0);
            line.append(" <yellow>").append(job.blocked.size()).append(" had to wait; at <white>x ").append(b.x())
                    .append(", z ").append(b.z()).append("</white> ").append(b.reason())
                    .append(".</yellow> <gray>Sort that out and use <white>/kingdom expand ").append(city.name())
                    .append("</white> to fill it in, at no cost.");
        }
        for (UUID member : k.members().keySet()) {
            Player p = Bukkit.getPlayer(member);
            if (p != null) {
                p.sendRichMessage(line.toString());
            }
        }
    }
}
