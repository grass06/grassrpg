package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.life.CityRoster;
import dev.minigame.rpg.life.CityRoster.Person;
import dev.minigame.rpg.life.CityRoster.Place;
import dev.minigame.rpg.life.Point;
import dev.minigame.rpg.life.Routines;
import dev.minigame.rpg.monster.Monsters;
import dev.minigame.rpg.npc.NpcManager;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.CityPaths;
import dev.minigame.rpg.worldgen.Site;
import dev.minigame.rpg.worldgen.Style;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Flying;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps the people of a {@link CityRoster} in the world while players are around to see them. Nobody
 * is saved: a city nobody visits is empty, and its people are back at whatever they'd be doing at
 * that hour as soon as someone comes near, also after a restart.
 */
final class CityPeople {

    /** How often {@link #tick} should run. */
    static final int PERIOD = 20;
    private static final int APPEAR = 100;
    private static final int VANISH = 130;
    private static final int PER_RUN = 8;
    /** Guards go after monsters this far from the castle. */
    private static final int GUARDED = 56;

    /** In a great city, only those this near to a player are about, and no more than so many. */
    private static final int GREAT_APPEAR = 56;
    private static final int GREAT_VANISH = 84;
    private static final int GREAT_CROWD = 48;

    /** A city with players nearby. */
    private static final class Town {
        City city;
        List<Person> people = List.of();
        Set<Cell> walkable = Set.of();
        final Map<UUID, Entity> bodies = new HashMap<>();
    }

    private final KingdomService kingdoms;
    private final NpcManager npcs;
    private final Monsters monsters;
    private final CityWorks works;
    private final CrownWars sieges;
    private final Map<String, Town> towns = new HashMap<>();

    CityPeople(KingdomService kingdoms, NpcManager npcs, Monsters monsters, CityWorks works, CrownWars sieges) {
        this.works = works;
        this.sieges = sieges;
        this.monsters = monsters;
        this.kingdoms = kingdoms;
        this.npcs = npcs;
    }

    void tick() {
        Map<String, Town> seen = new HashMap<>();
        for (Kingdom k : kingdoms.all()) {
            for (City c : k.cities()) {
                String key = k.id() + "/" + c.name();
                World world = Bukkit.getWorld(c.world());
                Town town = towns.get(key);
                int great = (c.districts() - 1) * 13;
                if (c.built().isEmpty() || world == null || !visited(world, c, great + (town == null ? APPEAR : VANISH))
                        || k.natural() && (works.busy(k, c) || sieges.besieged(k, c))) {
                    continue;
                }
                if (town == null) {
                    town = new Town();
                }
                seen.put(key, town);
                refresh(k, c, town);
                populate(world, c, town);
                defend(world, k, c, town);
            }
        }
        towns.forEach((key, town) -> {
            if (!seen.containsKey(key)) {
                town.bodies.values().forEach(npcs::remove);
            }
        });
        towns.clear();
        towns.putAll(seen);
    }

    private static boolean visited(World world, City c, int range) {
        for (Player p : world.getPlayers()) {
            if (Math.abs(p.getLocation().getBlockX() - c.x()) <= range && Math.abs(p.getLocation().getBlockZ() - c.z()) <= range) {
                return true;
            }
        }
        return false;
    }

    /** Works out again who lives there if the city has changed. */
    private static void refresh(Kingdom k, City c, Town town) {
        if (c.equals(town.city)) {
            return;
        }
        CityLayout layout = CityWorks.layout(k, c);
        Style style = CityWorks.style(k);
        town.city = c;
        town.people = CityRoster.of(k.id() + "/" + c.name(), layout, style, c.y(), c.level(), c.built());
        town.walkable = layout.walkable(c.level(), c.built().keySet(), style);
    }

    /** Brings in whoever is missing, a few at a time, and lets the rest know of changed jobs. */
    private void populate(World world, City c, Town town) {
        Iterator<Entity> standing = town.bodies.values().iterator();
        while (standing.hasNext()) {
            Entity body = standing.next();
            if (!body.isValid() || c.districts() > 1
                    && !near(world, body.getLocation().getX(), body.getLocation().getZ(), GREAT_VANISH)) { // its chunk unloaded, or someone removed it
                npcs.remove(body);
                standing.remove();
            }
        }
        int added = 0;
        for (Person p : town.people) {
            if (town.bodies.containsKey(p.id())) {
                npcs.reassign(p.id(), p.role(), point(world, c, p.work()), point(world, c, p.gather()));
                continue;
            }
            if (c.districts() > 1) {
                Cell at = whereabouts(world, p).cell();
                if (town.bodies.size() >= GREAT_CROWD || !near(world, c.x() + at.x(), c.z() + at.z(), GREAT_APPEAR)) {
                    continue;
                }
            }
            if (added >= PER_RUN || !loaded(world, c, p.home()) || !loaded(world, c, p.work()) || !loaded(world, c, p.gather())) {
                continue;
            }
            Entity body = npcs.spawnCitizen(world, p, c.name(), point(world, c, p.home()), point(world, c, p.work()),
                    point(world, c, p.gather()), (from, to) -> route(c, town, from, to));
            if (body != null) {
                town.bodies.put(p.id(), body);
                added++;
            }
        }
    }

    private static boolean near(World world, double x, double z, int range) {
        for (Player p : world.getPlayers()) {
            if (Math.abs(p.getX() - x) <= range && Math.abs(p.getZ() - z) <= range) {
                return true;
            }
        }
        return false;
    }

    /** Where somebody's day has them right now. */
    private static Place whereabouts(World world, Person p) {
        if (p.stays()) {
            return p.work();
        }
        String place = Routines.villager("home", "work").activityAt(Routines.hourFromDaytimeTicks(world.getTime())).place();
        return place.equals("home") ? p.home() : place.equals("work") ? p.work() : p.gather();
    }

    /** Sends the guards after any monster that has got in, each after the one nearest to them. */
    private void defend(World world, Kingdom k, City c, Town town) {
        List<Entity> guards = new ArrayList<>();
        Map<Entity, UUID> who = new HashMap<>();
        for (Person p : town.people) {
            Entity body = town.bodies.get(p.id());
            if (body != null && p.role().equals("guard")) {
                guards.add(body);
                who.put(body, p.id());
            }
        }
        if (guards.isEmpty()) {
            return;
        }
        int reach = GUARDED + (c.districts() - 1) * 13;
        List<LivingEntity> intruders = new ArrayList<>();
        for (Entity e : world.getNearbyEntities(new Location(world, c.x(), c.y() + 8, c.z()), reach, 24, reach,
                m -> monsters.isMonster(m) && monsters.banner(m).filter(k.id()::equals).isEmpty())) {
            if (e instanceof LivingEntity m && !m.isDead() && !(m instanceof Flying) && above(m, c)) {
                intruders.add(m);
            }
        }
        for (Entity guard : guards) {
            intruders.stream().min(Comparator.comparingDouble(m -> m.getLocation().distanceSquared(guard.getLocation())))
                    .ifPresent(m -> npcs.defend(who.get(guard), m));
        }
    }

    /** False for monsters in caves under the city, which guards can't get to. */
    private static boolean above(LivingEntity m, City c) {
        return m.getLocation().getBlock().getLightFromSky() > 3 || m.getLocation().getY() >= c.y() - 1;
    }

    private static boolean loaded(World world, City c, Place place) {
        return world.isChunkLoaded((c.x() + place.cell().x()) >> 4, (c.z() + place.cell().z()) >> 4);
    }

    private static Point point(World world, City c, Place place) {
        int x = c.x() + place.cell().x();
        int z = c.z() + place.cell().z();
        if (place.y() != null) {
            return new Point(x + 0.5, place.y(), z + 0.5);
        }
        Site.Surface s = world.isChunkLoaded(x >> 4, z >> 4) ? Site.surface(world, x, z, c.y()) : null;
        return new Point(x + 0.5, s == null ? c.y() : s.y() + 1, z + 0.5);
    }

    /** The way along the streets, or straight there if there is none. */
    private static List<Point> route(City c, Town town, Point from, Point to) {
        Cell start = new Cell((int) Math.floor(from.x()) - c.x(), (int) Math.floor(from.z()) - c.z());
        Cell end = new Cell((int) Math.floor(to.x()) - c.x(), (int) Math.floor(to.z()) - c.z());
        List<Point> way = new ArrayList<>();
        for (Cell cell : CityPaths.route(town.walkable, start, end)) {
            way.add(new Point(c.x() + cell.x() + 0.5, from.y(), c.z() + cell.z() + 0.5));
        }
        if (!way.isEmpty()) {
            way.remove(way.size() - 1);
        }
        way.add(to);
        return way;
    }
}
