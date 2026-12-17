package dev.minigame.rpg.plugin;

import dev.minigame.rpg.crown.CrownNames;
import dev.minigame.rpg.crown.CrownPlan;
import dev.minigame.rpg.crown.CrownPlan.Settlement;
import dev.minigame.rpg.crown.CrownPlan.Size;
import dev.minigame.rpg.crown.CrownPlan.Spot;
import dev.minigame.rpg.crown.Lay;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.monster.Regions;
import dev.minigame.rpg.worldgen.CityBuilder;
import dev.minigame.rpg.worldgen.CityBuilder.Blocked;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.Site;
import dev.minigame.rpg.worldgen.SiteSurvey;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The kingdoms that were always there. Where they lie follows from the world ({@link CrownPlan});
 * their cities are built when a player first comes within a good distance, one at a time and long
 * before anybody can see them. After that they're kingdoms like any other, which nobody can join.
 */
final class Crowns {

    /** How often {@link #tick} should run. */
    static final int PERIOD = 5;
    /** Cities go up when a player comes this near, and the land is planned from a little further. */
    private static final int BUILT_WITHIN = 1300;
    /** What an old kingdom has put by, and grows back to after a war: a victor takes a quarter of it. */
    static final Money TREASURY = Money.of(0, 4, 0, 0);
    /** Blocks between the outskirts of one of these cities and of any other. */
    private static final int BETWEEN = 40;
    /** And between them and land that players have claimed, so there's room left for a kingdom of their own to grow. */
    private static final int ROOM = 250;
    /** No city reaches further than this from its middle, so others needn't be looked at closely. */
    private static final int FURTHEST = 160;

    private record Square(String world, int x, int z) {
    }

    /** Somebody is being sent to build this. */
    private static final class Attempt {
        final World world;
        final CrownPlan plan;
        final int index;
        /** Every place with as many districts as it might have, then again with fewer. */
        final List<Spot> options = new ArrayList<>();
        int option;
        Holding land;
        CompletableFuture<Verdict> verdict;
        /** The city has been founded, and its builders are at work. */
        String founded;

        Attempt(World world, CrownPlan plan, int index) {
            this.world = world;
            this.plan = plan;
            this.index = index;
            for (int districts = settlement().size().districts; districts >= 1; districts--) {
                for (Spot s : settlement().spots()) {
                    if (s.districts() >= districts) {
                        options.add(new Spot(s.x(), s.z(), districts));
                    }
                }
            }
        }

        Settlement settlement() {
            return plan.cities().get(index);
        }
    }

    private final Plugin plugin;
    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final CityWorks works;
    private final Regions regions;
    private final CrownLedger ledger;
    /** Writes down all kingdoms, off the main thread. */
    private final Runnable save;
    private final Map<Square, CompletableFuture<CrownPlan>> plans = new HashMap<>();
    private final Map<String, Optional<Lay>> lays = new HashMap<>();
    private Attempt current;

    Crowns(Plugin plugin, KingdomService kingdoms, ClaimMap claims, CityWorks works, Regions regions, CrownLedger ledger, Runnable save) {
        this.plugin = plugin;
        this.kingdoms = kingdoms;
        this.claims = claims;
        this.works = works;
        this.regions = regions;
        this.ledger = ledger;
        this.save = save;
    }

    static String ruler(Kingdom k) {
        return CrownNames.ruler(k.id());
    }

    /** The plan of a kingdom, if it has been needed since the server started. */
    Optional<CrownPlan> plan(Kingdom k) {
        return k.capital().map(c -> plans.get(new Square(c.world(), CrownPlan.square(c.x()), CrownPlan.square(c.z()))))
                .filter(CompletableFuture::isDone).map(CompletableFuture::join);
    }

    Lay lay(World world) {
        return lays.computeIfAbsent(world.getName(), n -> Optional.ofNullable(regions.lay(world))).orElse(null);
    }

    /** True once everything that will ever be built of a kingdom stands. */
    boolean complete(Kingdom k) {
        CrownPlan plan = plan(k).orElse(null);
        if (plan == null) {
            return false;
        }
        for (int i = 0; i < plan.cities().size(); i++) {
            Optional<City> c = i == 0 ? k.capital() : k.city(plan.cities().get(i).name());
            if (c.isPresent() ? works.busy(k, c.get()) : !ledger.refused(k.id(), i)) {
                return false;
            }
        }
        return true;
    }

    void tick() {
        if (current != null) {
            try {
                work();
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not build " + current.settlement().name(), e);
                give(current, true);
            }
            return;
        }
        Attempt best = null;
        double bestFar = BUILT_WITHIN;
        for (Player p : Bukkit.getOnlinePlayers()) {
            World world = p.getWorld();
            Lay lay = world.getEnvironment() == World.Environment.NORMAL ? lay(world) : null;
            if (lay == null) {
                continue;
            }
            int px = p.getLocation().getBlockX();
            int pz = p.getLocation().getBlockZ();
            for (int sx = CrownPlan.square(px - BUILT_WITHIN); sx <= CrownPlan.square(px + BUILT_WITHIN); sx++) {
                for (int sz = CrownPlan.square(pz - BUILT_WITHIN); sz <= CrownPlan.square(pz + BUILT_WITHIN); sz++) {
                    CrownPlan plan = planned(world, lay, sx, sz);
                    int next = plan == null ? -1 : next(world, plan, px, pz);
                    if (next < 0) {
                        continue;
                    }
                    Spot at = plan.cities().get(next).spots().get(0);
                    double far = Math.hypot(at.x() - px, at.z() - pz);
                    if (far < bestFar) {
                        bestFar = far;
                        best = new Attempt(world, plan, next);
                    }
                }
            }
        }
        current = best;
    }

    private CrownPlan planned(World world, Lay lay, int sx, int sz) {
        CompletableFuture<CrownPlan> plan = plans.computeIfAbsent(new Square(world.getName(), sx, sz),
                s -> CompletableFuture.supplyAsync(() -> CrownPlan.of(world.getSeed(), sx, sz, lay)).exceptionally(e -> {
                    plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not plan the kingdom at " + sx + ", " + sz, e);
                    return new CrownPlan(sx, sz, "", List.of());
                }));
        return plan.isDone() ? plan.join() : null;
    }

    private static UUID id(World world, CrownPlan plan) {
        return CrownPlan.id(world.getName(), world.getSeed(), plan.squareX(), plan.squareZ());
    }

    /** What to build next in a kingdom: its capital, then whatever's nearest to the player; -1 if there's nothing left. */
    private int next(World world, CrownPlan plan, int px, int pz) {
        UUID id = id(world, plan);
        Kingdom k = kingdoms.byId(id).orElse(null);
        if (plan.cities().isEmpty() || ledger.refused(id, 0)) {
            return -1;
        }
        if (k == null || k.capital().isEmpty()) {
            return 0;
        }
        int best = -1;
        double bestFar = Double.MAX_VALUE;
        for (int i = 1; i < plan.cities().size(); i++) {
            Settlement s = plan.cities().get(i);
            double far = Math.hypot(s.spots().get(0).x() - px, s.spots().get(0).z() - pz);
            if (far < bestFar && k.city(s.name()).isEmpty() && !ledger.refused(id, i)) {
                best = i;
                bestFar = far;
            }
        }
        return best;
    }

    /** Takes the attempt in hand a step further. */
    private void work() {
        Attempt a = current;
        UUID id = id(a.world, a.plan);
        if (a.founded != null) {
            Kingdom k = kingdoms.byId(id).orElse(null);
            if (k == null || k.city(a.founded).filter(c -> works.busy(k, c)).isEmpty()) {
                current = null;
            }
            return;
        }
        if (a.land == null) {
            while (a.option < a.options.size() && crowded(a.world, a.options.get(a.option))) {
                a.option++;
            }
            if (a.option == a.options.size()) {
                give(a, true);
                return;
            }
            Spot spot = a.options.get(a.option);
            Kingdom k = kingdoms.byId(id).orElseGet(() -> make(id, a));
            City rough = new City(a.settlement().name(), a.world.getName(), spot.x(), 64, spot.z(), City.MAX_LEVEL, 0, spot.districts(), Map.of());
            a.land = works.hold(rough, CityWorks.layout(k, rough, a.index == 0), a.world);
        } else if (a.verdict == null) {
            if (a.land.ready()) {
                survey(a, id);
            }
        } else if (a.verdict.isDone()) {
            Verdict v = a.verdict.join();
            if (v.blocked == null) {
                found(a, id, v);
            } else {
                another(a, v.blocked);
            }
        }
    }

    /** On to the next place; one with fewer districts at the same spot still has its land loaded, but that's soon done again. */
    private void another(Attempt a, Blocked why) {
        Spot s = a.options.get(a.option);
        plugin.getLogger().fine(() -> a.settlement().name() + " can't stand at " + s + ": " + why);
        a.land.release();
        a.land = null;
        a.verdict = null;
        a.option++;
    }

    private void give(Attempt a, boolean up) {
        if (a.land != null && a.founded == null) {
            a.land.release();
        }
        if (up) {
            ledger.refuse(id(a.world, a.plan), a.index);
        }
        current = null;
    }

    /** The kingdom, which isn't known to anybody until its capital is founded. */
    private Kingdom make(UUID id, Attempt a) {
        String name = a.plan.name();
        java.util.Random r = new java.util.Random(id.getMostSignificantBits());
        while (kingdoms.byName(name).isPresent()) {
            name = CrownNames.realm(r);
        }
        UUID ruler = UUID.nameUUIDFromBytes(("ruler/" + id).getBytes(StandardCharsets.UTF_8));
        return new Kingdom(id, name, ruler, Instant.now());
    }

    /** What has been found out about a place: the builder to start with, or what's wrong with it. */
    private record Verdict(City city, CityLayout layout, CityBuilder builder, Blocked blocked) {
    }

    /**
     * Looks at the place in hand. Whether a whole city can stand there takes a while to work out, so that's
     * done off the main thread; its land is loaded and nobody's yet.
     */
    private void survey(Attempt a, UUID id) {
        World world = a.world;
        Spot spot = a.options.get(a.option);
        Site.Surface ground = Site.surface(world, spot.x(), spot.z(), world.getHighestBlockYAt(spot.x(), spot.z(), HeightMap.MOTION_BLOCKING_NO_LEAVES));
        if (ground == null || ground.kind() != SiteSurvey.Kind.GROUND) {
            hopeless(a, new Blocked("there's no solid ground", spot.x(), spot.z()));
            return;
        }
        boolean capital = a.index == 0;
        Kingdom k = kingdoms.byId(id).orElseGet(() -> make(id, a));
        City city = new City(capital ? k.name() : a.settlement().name(), world.getName(), spot.x(), ground.y() + 1, spot.z(),
                a.settlement().size().level, 0, spot.districts(), Map.of());
        CityLayout layout = CityWorks.layout(k, city, capital);
        CityBuilder builder = works.scout(k, city, layout, world);
        Blocked castle = builder.checkCastle();
        if (castle != null) {
            hopeless(a, castle);
            return;
        }
        Supplier<Verdict> look = () -> {
            builder.prepare(city.level());
            return new Verdict(city, layout, builder, trouble(builder, layout, city.level()));
        };
        // Should something not bear being looked at from there after all, it's done the slow way.
        a.verdict = CompletableFuture.supplyAsync(look).exceptionallyAsync(e -> {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Looking at the land for " + city.name() + " again", e);
            return look.get();
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /** The castle doesn't fit, and won't with fewer districts around it either. */
    private void hopeless(Attempt a, Blocked why) {
        Spot s = a.options.get(a.option);
        another(a, why);
        a.options.subList(a.option, a.options.size()).removeIf(o -> o.x() == s.x() && o.z() == s.z());
    }

    private void found(Attempt a, UUID id, Verdict v) {
        Kingdom k = kingdoms.byId(id).orElseGet(() -> {
            Kingdom made = make(id, a);
            return kingdoms.restore(id, made.name(), made.founder(), made.foundedAt(), Map.of(), TREASURY.copper());
        });
        if (a.index == 0) {
            k.foundCapital(v.city);
        } else {
            k.restoreTown(v.city);
        }
        works.claimFor(k, v.city, v.layout);
        v.builder.buildCastle();
        works.start(k, v.city, v.builder, a.land);
        a.founded = v.city.name();
        save.run(); // or after a crash nobody would know whose city this is
    }

    private static Blocked trouble(CityBuilder builder, CityLayout layout, int level) {
        Blocked hole = builder.brokenStreet();
        if (hole != null) {
            return hole;
        }
        var gaps = builder.gaps();
        int plots = (int) layout.plots().stream().filter(p -> p.level() <= level).count();
        if (!CityBuilder.nearlyAll(plots - gaps.size(), plots)) {
            return gaps.get(0);
        }
        return level >= CityLayout.WALL_LEVEL ? builder.checkWall() : null;
    }

    /** True if there's a city or players' land too near by now. */
    private boolean crowded(World world, Spot spot) {
        int reach = CrownPlan.reach(spot.districts()) + BETWEEN;
        // Nor does a city go up around somebody who's standing there.
        if (world.getPlayers().stream().anyMatch(p -> Math.abs(p.getX() - spot.x()) < reach && Math.abs(p.getZ() - spot.z()) < reach)) {
            return true;
        }
        int room = CrownPlan.reach(spot.districts()) + ROOM;
        for (Kingdom k : kingdoms.all()) {
            if (!k.natural() && claims.claimsOf(k.id()).stream().anyMatch(c -> c.world().equals(world.getName())
                    && Math.abs(c.x() * 16 + 8 - spot.x()) < room && Math.abs(c.z() * 16 + 8 - spot.z()) < room)) {
                return true;
            }
            for (City c : k.cities()) {
                if (Math.abs(c.x() - spot.x()) > reach + FURTHEST || Math.abs(c.z() - spot.z()) > reach + FURTHEST) {
                    continue;
                }
                CityLayout layout = CityWorks.layout(k, c);
                if (c.world().equals(world.getName()) && Math.abs(c.x() - spot.x()) < reach + layout.reachX(City.MAX_LEVEL)
                        && Math.abs(c.z() - spot.z()) < reach + layout.reachZ(City.MAX_LEVEL)) {
                    return true;
                }
            }
        }
        return !world.getWorldBorder().isInside(new org.bukkit.Location(world, spot.x() + reach, 64, spot.z() + reach))
                || !world.getWorldBorder().isInside(new org.bukkit.Location(world, spot.x() - reach, 64, spot.z() - reach));
    }
}
