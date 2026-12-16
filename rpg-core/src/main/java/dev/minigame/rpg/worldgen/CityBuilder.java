package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.CityLayout.Plot;
import dev.minigame.rpg.worldgen.CityLayout.WallPart;
import dev.minigame.rpg.worldgen.CityLayout.WallSpot;
import dev.minigame.rpg.worldgen.Site.Surface;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.structure.StructureRotation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Puts a {@link CityLayout} into the world, one part at a time. A part is a building or a stretch of
 * city wall, known by its number. Nothing players have made is ever replaced: a part that would need
 * that is reported as {@link Blocked} instead.
 *
 * <p>{@link #prepare} first settles the height of the whole city's ground with a {@link Grade}, so it
 * follows the land but never breaks in two at a ledge. A building only goes up where a street leads
 * to it from the castle, and the wall only as a whole, around a city that's there.
 */
public final class CityBuilder {

    /** Wall sections are numbered from here, buildings from 0. */
    public static final int WALL_PARTS = 1000;
    /** The level at which the city fills all the land inside its wall. */
    private static final int WALL_INSIDE = CityLayout.WALL_LEVEL - 1;
    private static final int WALL_HEIGHT = 6;
    private static final int TOWER_RISE = 5;
    private static final int MAX_WALL_DEPTH = 40;
    /** Streets and buildings are built up over drops this deep, and cut into hills this high. */
    private static final int MAX_FILL = 24;
    private static final int MAX_CUT = 8;
    /** How far above the castle's floor to look for land, and how far below. */
    private static final int LOOK_UP = 24;
    private static final int LOOK_DOWN = 56;
    /** A part this much higher or lower than the city around it doesn't belong to it. */
    private static final int STRAY = 4;
    private static final int MAX_STEP = 2;
    private static final int MAX_RAMP = 16;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** Says whether the chunk at these chunk coordinates may be built on. */
    public interface Land {
        boolean ours(int chunkX, int chunkZ);
    }

    /** Why a part can't be built, and where the trouble is. */
    public record Blocked(String reason, int x, int z) {
    }

    /** What came of trying to build a part: the height of its floor, or what is in the way. */
    public record Outcome(int floorY, Blocked blocked) {
        public boolean built() {
            return blocked == null;
        }
    }

    private static final Map<String, BlockData> BLOCKS = new HashMap<>();

    private final World world;
    private final int x0;
    private final int y0;
    private final int z0;
    private final CityLayout layout;
    private final Style style;
    private final Land land;
    private final Map<Integer, Integer> built;
    private final List<Map<Cell, WallSpot>> wall;

    // What prepare() works out.
    private int level;
    private final Map<Cell, Integer> pavement = new LinkedHashMap<>();
    private final Map<Cell, Blocked> badStreets = new HashMap<>();
    private final Set<Cell> reached = new HashSet<>();
    private final Map<Integer, Integer> floors = new HashMap<>();
    private final Map<Integer, Integer> wallBases = new HashMap<>();
    private final Map<Integer, List<Block>> strays = new HashMap<>();
    /** Blocks of stray parts, seen as air because they go before anything else is built there. */
    private final Set<Block> doomed = new HashSet<>();
    private Grade wallGrade;
    private int maxCut = MAX_CUT;
    private int maxFill = MAX_FILL;

    /**
     * @param y     floor level of the castle
     * @param built the parts that stand already, with the height of their floor
     */
    public CityBuilder(World world, int x, int y, int z, CityLayout layout, Style style, Land land, Map<Integer, Integer> built) {
        this.world = world;
        this.x0 = x;
        this.y0 = y;
        this.z0 = z;
        this.layout = layout;
        this.style = style;
        this.land = land;
        this.built = new HashMap<>(built);
        this.wall = layout.wallSections();
    }

    /** Be choosier than needed, for picking a site: as a city grows, its ground comes out slightly different. */
    public CityBuilder cautious() {
        maxCut = MAX_CUT - 2;
        maxFill = MAX_FILL - 2;
        return this;
    }

    /** The parts that go up when a city reaches {@code level}. */
    public List<Integer> partsAt(int level) {
        List<Integer> parts = new ArrayList<>();
        for (Plot p : layout.plots()) {
            if (p.level() == level) {
                parts.add(p.id());
            }
        }
        if (level == CityLayout.WALL_LEVEL) {
            for (int i = 0; i < wall.size(); i++) {
                parts.add(WALL_PARTS + i);
            }
        }
        return parts;
    }

    /** Parts a city at {@code level} should have but doesn't, or has in the wrong place. Needs {@link #prepare}. */
    public List<Integer> missing() {
        List<Integer> missing = new ArrayList<>();
        for (int at = 1; at <= level; at++) {
            for (int part : partsAt(at)) {
                if (lacks(part)) {
                    missing.add(part);
                }
            }
        }
        return missing;
    }

    private boolean lacks(int part) {
        return !built.containsKey(part) || strays.containsKey(part);
    }

    /** Why {@code part} can't be built right now, or null if it can. Needs {@link #prepare}. */
    public Blocked check(int part) {
        return (part >= WALL_PARTS ? wallSection(part, false) : plot(layout.plots().get(part), false)).blocked;
    }

    /** Builds {@code part}, unless something is in the way. Needs {@link #prepare}, and the streets paved. */
    public Outcome build(int part) {
        Outcome outcome = part >= WALL_PARTS ? wallSection(part, true) : plot(layout.plots().get(part), true);
        if (outcome.built()) {
            built.put(part, outcome.floorY);
        }
        return outcome;
    }

    /** Where a street would have a hole in it, or null if they're all whole. Needs {@link #prepare}. */
    public Blocked brokenStreet() {
        for (Map.Entry<Cell, Integer> e : layout.streets().entrySet()) {
            Cell c = e.getKey();
            if (e.getValue() <= level && !reached.contains(c)) {
                return badStreets.getOrDefault(c, new Blocked("a street would break off", x0 + c.x(), z0 + c.z()));
            }
        }
        return null;
    }

    /** Why a whole city can't stand here, every street, building and stretch of wall, or null if it can. */
    public Blocked checkAll() {
        Blocked street = brokenStreet();
        if (street != null) {
            return street;
        }
        List<Blocked> gaps = gaps();
        return gaps.isEmpty() ? checkWall() : gaps.get(0);
    }

    /**
     * Why the city wall shouldn't go up, or null if it can: every stretch of it must be possible, and so
     * must nearly all the buildings it's meant to surround.
     */
    public Blocked checkWall() {
        for (int part : partsAt(CityLayout.WALL_LEVEL)) {
            Blocked b = lacks(part) ? check(part) : null;
            if (b != null) {
                return b;
            }
        }
        List<Blocked> gaps = gaps();
        return nearlyAll(layout.plots().size() - gaps.size(), layout.plots().size()) ? null : gaps.get(0);
    }

    /** What's wrong with each plot that has no building and can't get one. */
    public List<Blocked> gaps() {
        return layout.plots().stream().filter(p -> p.level() <= level && lacks(p.id())).map(p -> check(p.id()))
                .filter(Objects::nonNull).toList();
    }

    /** True if enough of a city's plots can be used for it to look like a city. */
    public static boolean nearlyAll(int usable, int of) {
        return usable * 10 >= of * 9;
    }

    // ------------------------------------------------------------------ planning

    /** Surveys the land and settles how high everything in a city at {@code level} goes. */
    public void prepare(int level) {
        this.level = level;
        pavement.clear();
        badStreets.clear();
        reached.clear();
        floors.clear();
        wallBases.clear();
        strays.clear();
        doomed.clear();
        int rx = layout.reachX(CityLayout.WALL_LEVEL);
        int rz = layout.reachZ(CityLayout.WALL_LEVEL);
        Map<Cell, WallPart> walled = new HashMap<>();
        for (int i = 0; i < wall.size(); i++) {
            if (built.containsKey(WALL_PARTS + i)) {
                wall.get(i).forEach((c, spot) -> walled.put(c, spot.part()));
            }
        }
        Map<Cell, Surface> land = new HashMap<>();
        Map<Cell, Integer> paved = new HashMap<>();
        Map<Cell, Integer> natural = new HashMap<>();
        for (int x = -rx; x <= rx; x++) {
            for (int z = -rz; z <= rz; z++) {
                Cell c = new Cell(x, z);
                Surface s = walled.containsKey(c) ? underWall(c, walled.get(c), null) : surface(c);
                if (s == null) {
                    continue;
                }
                land.put(c, s);
                if (isPavement(c, s.y())) {
                    paved.put(c, s.y());
                }
                if (pavable(s) || isPavement(c, s.y())) {
                    natural.put(c, s.y());
                }
            }
        }
        Map<Cell, Integer> even = new HashMap<>();
        natural.keySet().forEach(c -> even.put(c, median(natural, c)));

        // What's there already and hangs together with the castle stays where it is.
        paved.keySet().retainAll(connected(paved));
        Plot castle = layout.castle();
        Map<Cell, Integer> fixed = new HashMap<>(paved);
        fill(fixed, castle.x1() - 1, castle.z1() - 1, castle.x2() + 1, castle.z2() + 1, y0 - 1);
        Map<Cell, Integer> buildings = new HashMap<>(); // their height is the street's, never the other way round
        Grade first = new Grade(rx, rz, fixed::get, even::get);
        for (Plot p : layout.plots()) {
            if (!built.containsKey(p.id())) {
                continue;
            }
            int floor = built.get(p.id());
            List<Block> blocks = Math.abs(floor - 1 - streetLevel(p, first::at)) > STRAY ? untouched(p, floor) : null;
            if (blocks == null) {
                fill(buildings, p.x1(), p.z1(), p.x2(), p.z2(), floor - 1);
                continue;
            }
            strays.put(p.id(), blocks);
            doomed.addAll(blocks);
            for (int x = p.x1(); x <= p.x2(); x++) {
                for (int z = p.z1(); z <= p.z2(); z++) {
                    Surface s = surface(new Cell(x, z));
                    if (s != null && pavable(s)) {
                        even.put(new Cell(x, z), s.y());
                    }
                }
            }
        }

        // Level by level, the way a city grows, so that planning all of it ahead comes out the same.
        Map<Cell, Integer> streets = new HashMap<>(paved);
        for (int step = 1; step <= level; step++) {
            int now = step;
            Grade grade = new Grade(rx, rz, fixed::get, even::get);
            layout.streets().forEach((c, at) -> {
                if (at == now && !paved.containsKey(c)) {
                    planStreet(c, land.get(c), grade.at(c));
                }
            });
            streets.putAll(pavement);
            reached.clear();
            reached.addAll(connected(streets));
            pavement.keySet().retainAll(reached);
            fixed.putAll(pavement);
            for (Plot p : layout.plots()) {
                if (p.level() == now && lacks(p.id())) {
                    Cell door = p.place(layout.design(p, style).entrance(), -1);
                    int y = streets.containsKey(door) ? streets.get(door) : grade.at(door);
                    floors.put(p.id(), y + 1);
                    if (check(p.id()) == null) {
                        fill(buildings, p.x1(), p.z1(), p.x2(), p.z2(), y);
                    }
                }
            }
        }
        if (level >= CityLayout.WALL_LEVEL) {
            fixed.putAll(buildings);
            wallGrade = new Grade(rx, rz, fixed::get, even::get);
            planWall();
            planRamps(streets);
        }
    }

    private void planStreet(Cell c, Surface s, Integer y) {
        int x = x0 + c.x();
        int z = z0 + c.z();
        Blocked foreign = foreign(c.x(), c.z(), c.x(), c.z());
        if (foreign != null) {
            badStreets.put(c, foreign);
        } else if (s == null || y == null) {
            badStreets.put(c, new Blocked("the land is far too steep", x, z));
        } else if (!pavable(s) && !isPavement(c, s.y())) {
            badStreets.put(c, new Blocked("something is built in the way of a street", x, z));
        } else if (y - s.y() > maxFill) {
            badStreets.put(c, new Blocked("the ground drops more than " + maxFill + " blocks", x, z));
        } else if (s.y() - y > maxCut) {
            badStreets.put(c, new Blocked("the ground rises more than " + maxCut + " blocks", x, z));
        } else {
            pavement.put(c, s.kind() == Kind.LIQUID ? Math.max(y, s.y()) : y);
        }
    }

    /** The street spots one can walk to from the castle, given the height of each. */
    private Set<Cell> connected(Map<Cell, Integer> heights) {
        Plot castle = layout.castle();
        Set<Cell> seen = new HashSet<>();
        ArrayDeque<Cell> open = new ArrayDeque<>();
        heights.forEach((c, y) -> {
            if (Math.abs(y - (y0 - 1)) <= STRAY && c.x() >= castle.x1() - 3 && c.x() <= castle.x2() + 3
                    && c.z() >= castle.z1() - 3 && c.z() <= castle.z2() + 3 && seen.add(c)) {
                open.add(c);
            }
        });
        while (!open.isEmpty()) {
            Cell c = open.poll();
            for (int[] d : SIDES) {
                Cell next = new Cell(c.x() + d[0], c.z() + d[1]);
                Integer y = heights.get(next);
                if (y != null && Math.abs(y - heights.get(c)) <= MAX_STEP && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        return seen;
    }

    /** The height of the street along the front of a plot. */
    private int streetLevel(Plot p, Function<Cell, Integer> heights) {
        int[] front = new int[p.width()];
        for (int i = 0; i < front.length; i++) {
            Integer y = heights.apply(p.place(i, -1));
            front[i] = y == null ? y0 - 1 : y;
        }
        Arrays.sort(front);
        return front[front.length / 2];
    }

    private static void fill(Map<Cell, Integer> heights, int x1, int z1, int x2, int z2, int y) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                heights.put(new Cell(x, z), y);
            }
        }
    }

    /** Evens out boulders and single holes. */
    private static int median(Map<Cell, Integer> heights, Cell c) {
        int[] near = new int[25];
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Integer y = heights.get(new Cell(c.x() + dx, c.z() + dz));
                if (y != null) {
                    near[n++] = y;
                }
            }
        }
        Arrays.sort(near, 0, n);
        return near[n / 2];
    }

    /** The blocks of a building of ours, or null if players have made it theirs. */
    private List<Block> untouched(Plot p, int floorY) {
        List<Block> blocks = new ArrayList<>();
        int changed = 0;
        Map<Pos, String> design = layout.design(p, style).blocks();
        for (Map.Entry<Pos, String> e : design.entrySet()) {
            Cell c = p.place(e.getKey().x(), e.getKey().z());
            Block b = world.getBlockAt(x0 + c.x(), floorY + e.getKey().y(), z0 + c.z());
            if (b.getState(false) instanceof Container box && !box.getInventory().isEmpty()) {
                return null;
            }
            Material wanted = data(e.getValue(), rotation(p.front())).getMaterial();
            if (b.getType() != wanted) {
                changed++;
            } else if (!wanted.isAir()) {
                blocks.add(b);
            }
        }
        return changed * 10 > design.size() ? null : blocks;
    }

    private void planWall() {
        for (int i = 0; i < wall.size(); i++) {
            Map<Cell, WallSpot> section = wall.get(i);
            int part = WALL_PARTS + i;
            int high = section.keySet().stream().mapToInt(wallGrade::at).max().orElseThrow();
            wallBases.put(part, high);
            if (!built.containsKey(part)) {
                continue;
            }
            // Stretches that stand, but lower than the city they should protect, are done again.
            WallSpot any = section.values().iterator().next();
            boolean tower = any.part() == WallPart.TOWER || any.part() == WallPart.TOWER_INSIDE;
            int top = y0 + 2 * LOOK_UP;
            while (top > y0 - LOOK_DOWN && !isWall(world.getBlockAt(x0 + any.anchor().x(), top, z0 + any.anchor().z()))) {
                top--;
            }
            if (high + WALL_HEIGHT + (tower ? TOWER_RISE : 0) - top > STRAY) {
                List<Block> blocks = new ArrayList<>();
                section.forEach((c, spot) -> underWall(c, spot.part(), blocks));
                strays.put(part, blocks);
                doomed.addAll(blocks);
            }
        }
    }

    /** Where the avenues leave the gates higher or lower than the land outside, they run on until they meet it. */
    private void planRamps(Map<Cell, Integer> streets) {
        for (int[] d : SIDES) {
            int end = d[0] != 0 ? layout.reachX(level) : layout.reachZ(level);
            Cell last = new Cell(d[0] * end, d[1] * end);
            if (!reached.contains(last)) {
                continue;
            }
            int y = streets.get(last);
            for (int t = end + 1; t <= end + MAX_RAMP; t++) {
                Surface ground = surface(new Cell(d[0] * t, d[1] * t));
                if (ground == null || !pavable(ground) || Math.abs(ground.y() - y) <= 1) {
                    break;
                }
                y += Integer.signum(ground.y() - y);
                for (int w = -2; w <= 2; w++) {
                    Cell c = new Cell(d[0] * t + (d[0] == 0 ? w : 0), d[1] * t + (d[1] == 0 ? w : 0));
                    planStreet(c, surface(c), y);
                }
            }
        }
    }

    /** The street spots to pave, with the height of each. Needs {@link #prepare}. */
    public Map<Cell, Integer> streets() {
        return new LinkedHashMap<>(pavement);
    }

    // ------------------------------------------------------------------ looking at the land

    private Kind kind(int x, int y, int z) {
        Block b = world.getBlockAt(x, y, z);
        return doomed.contains(b) ? Kind.AIR : Site.kind(b);
    }

    /** The top of the land at a spot, under plants, trees and stray parts. */
    private Surface surface(Cell c) {
        int x = x0 + c.x();
        int z = z0 + c.z();
        int cap = y0 + LOOK_UP;
        int from = Math.min(cap, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING) + 1);
        for (int y = from; y >= y0 - LOOK_DOWN; y--) {
            Kind kind = kind(x, y, z);
            if (kind != Kind.AIR && kind != Kind.PLANT && kind != Kind.TREE) {
                return y == cap ? null : new Surface(y, kind);
            }
        }
        return null;
    }

    /** The land below the city wall, or the street through its gate. Adds the wall's blocks to {@code blocks}. */
    private Surface underWall(Cell c, WallPart part, List<Block> blocks) {
        int x = x0 + c.x();
        int z = z0 + c.z();
        boolean underArch = false;
        for (int y = y0 + 2 * LOOK_UP; y >= y0 - LOOK_DOWN; y--) {
            Block b = world.getBlockAt(x, y, z);
            Kind kind = Site.kind(b);
            if (isWall(b) && !underArch) {
                if (blocks != null) {
                    blocks.add(b);
                }
                underArch = part == WallPart.GATE && world.getBlockAt(x, y - 1, z).getType().isAir();
            } else if (kind != Kind.AIR && kind != Kind.PLANT && kind != Kind.TREE) {
                return new Surface(y, kind);
            }
        }
        return null;
    }

    private boolean isWall(Block b) {
        String name = b.getType().getKey().getKey();
        return name.equals(style.stone()) || name.equals(style.planks()) || name.equals("ladder") || name.equals("lantern");
    }

    private boolean isPavement(Cell c, int y) {
        if (!layout.streets().containsKey(c)) {
            return false;
        }
        String name = world.getBlockAt(x0 + c.x(), y, z0 + c.z()).getType().getKey().getKey();
        return style.street().contains(name) || name.equals(style.planks());
    }

    /** Takes down a part in the wrong place, apart from what has been built over already. */
    private void demolish(int part) {
        List<Block> blocks = strays.remove(part);
        if (blocks != null) {
            for (Block b : blocks) {
                if (doomed.remove(b)) {
                    b.setType(Material.AIR, false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the castle

    /** Why the castle can't stand here, or null if it can. */
    public Blocked checkCastle() {
        Plot p = layout.castle();
        Blocked foreign = foreign(p.x1() - Site.MARGIN, p.z1() - Site.MARGIN, p.x2() + Site.MARGIN, p.z2() + Site.MARGIN);
        return foreign != null ? foreign : blocked(surveyCastle(p), SiteSurvey.MAX_RISE, SiteSurvey.MAX_DIP);
    }

    private SiteSurvey.Result surveyCastle(Plot p) {
        return Site.survey(world, x0 + p.x1() - Site.MARGIN, z0 + p.z1() - Site.MARGIN, x0 + p.x2() + Site.MARGIN,
                z0 + p.z2() + Site.MARGIN, y0, Castle.HEIGHT);
    }

    public void buildCastle() {
        Plot p = layout.castle();
        Site.level(world, y0, surveyCastle(p), data(style.stone(), StructureRotation.NONE));
        StructureRotation turn = rotation(p.front());
        layout.castleDesign(style).blocks().forEach((pos, block) ->
                set(p.place(pos.x(), pos.z()), y0 + pos.y(), block, turn));
    }

    // ------------------------------------------------------------------ buildings

    private Outcome plot(Plot p, boolean build) {
        Blocked foreign = foreign(p.x1(), p.z1(), p.x2(), p.z2());
        if (foreign != null) {
            return new Outcome(0, foreign);
        }
        Design d = layout.design(p, style);
        Cell door = p.place(d.entrance(), -1);
        if (!reached.contains(door)) {
            return new Outcome(0, badStreets.entrySet().stream()
                    .min(Comparator.comparingInt(e -> Math.abs(e.getKey().x() - door.x()) + Math.abs(e.getKey().z() - door.z())))
                    .map(Map.Entry::getValue)
                    .orElseGet(() -> new Blocked("no street leads there", x0 + door.x(), z0 + door.z())));
        }
        int floorY = floors.get(p.id());
        int height = 1 + d.blocks().keySet().stream().mapToInt(Pos::y).max().orElse(0);
        SiteSurvey.Result survey = SiteSurvey.survey(this::kind, x0 + p.x1(), z0 + p.z1(), x0 + p.x2(), z0 + p.z2(), floorY,
                height, maxCut, maxFill);
        Blocked problem = blocked(survey, maxCut, maxFill);
        if (problem != null || !build) {
            return new Outcome(floorY, problem);
        }
        demolish(p.id());
        Site.level(world, floorY, survey, data(style.stone(), StructureRotation.NONE));
        StructureRotation turn = rotation(p.front());
        d.blocks().forEach((pos, block) -> set(p.place(pos.x(), pos.z()), floorY + pos.y(), block, turn));
        d.signs().forEach((pos, text) -> {
            Cell c = p.place(pos.x(), pos.z());
            if (world.getBlockAt(x0 + c.x(), floorY + pos.y(), z0 + c.z()).getState() instanceof Sign sign) {
                sign.getSide(Side.FRONT).line(1, Component.text(text));
                sign.update(false, false);
            }
        });
        return new Outcome(floorY, null);
    }

    private static Blocked blocked(SiteSurvey.Result survey, int maxRise, int maxDip) {
        if (survey.buildable()) {
            return null;
        }
        SiteSurvey.Spot spot = survey.nearest();
        String reason = switch (spot.problem()) {
            case HILL -> "the ground rises more than " + maxRise + " blocks";
            case DROP -> "there's a hole or water more than " + maxDip + " blocks deep";
            case FLOODED -> "there's water or lava above the ground";
            case BUILT_ON -> "something is built or planted there";
        };
        return new Blocked(reason, spot.x(), spot.z());
    }

    private Blocked foreign(int x1, int z1, int x2, int z2) {
        for (int cx = (x0 + x1) >> 4; cx <= (x0 + x2) >> 4; cx++) {
            for (int cz = (z0 + z1) >> 4; cz <= (z0 + z2) >> 4; cz++) {
                if (!land.ours(cx, cz)) {
                    return new Blocked("the land belongs to another kingdom, or is too close to spawn", cx * 16 + 8, cz * 16 + 8);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ streets

    private static boolean pavable(Surface s) {
        return s.kind() == Kind.GROUND || s.kind() == Kind.LIQUID;
    }

    /** Paves one spot of street at height {@code y}, clearing plants and trees and bridging water. */
    public void pave(Cell c, int y) {
        int x = x0 + c.x();
        int z = z0 + c.z();
        Surface s = surface(c);
        if (s == null || !pavable(s) && !isPavement(c, s.y()) || !clearTrees(x, s.y() + 1, z)) {
            return;
        }
        for (int cut = s.y(); cut > y; cut--) {
            air(c, cut);
        }
        if (y > s.y()) {
            String under = y - s.y() > 2 ? style.stone() : "dirt";
            for (int fill = y - 1; fill > s.y() || fill > s.y() - MAX_FILL && kind(x, fill, z) == Kind.LIQUID; fill--) {
                set(c, fill, under, StructureRotation.NONE);
            }
        }
        List<String> stones = style.street();
        int pick = Math.floorMod((x * 73856093 ^ z * 19349663) >> 3, stones.size());
        set(c, y, s.kind() == Kind.LIQUID && y == s.y() ? style.planks() : stones.get(pick), StructureRotation.NONE);
    }

    /**
     * Clears trees and plants standing at x, z. Refuses if there is a log with something built next to
     * it, which is more likely a log cabin than a tree.
     */
    private boolean clearTrees(int x, int y, int z) {
        List<Block> clear = new ArrayList<>();
        boolean log = false;
        for (int h = 0; h < SiteSurvey.TREE_HEIGHT; h++) {
            Block b = world.getBlockAt(x, y + h, z);
            Kind kind = Site.kind(b);
            if (kind == Kind.TREE || kind == Kind.PLANT) {
                clear.add(b);
                log |= Tag.LOGS.isTagged(b.getType());
            } else if (kind != Kind.AIR) {
                break;
            }
        }
        if (log && cabinNear(x, y, z)) {
            return false;
        }
        clear.forEach(b -> b.setType(Material.AIR)); // with physics, so the rest of the crown decays
        return true;
    }

    private boolean cabinNear(int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Cell c = new Cell(x + dx - x0, z + dz - z0);
                if (cityOwn(c)) {
                    continue;
                }
                for (int dy = 0; dy < 5; dy++) {
                    Block b = world.getBlockAt(x + dx, y + dy, z + dz);
                    Kind kind = Site.kind(b);
                    String name = b.getType().getKey().getKey();
                    boolean ours = style.street().contains(name) || name.equals(style.stone()) || doomed.contains(b)
                            || name.equals(style.planks()) && layout.streets().containsKey(c); // a bridge
                    if ((kind == Kind.BUILT || kind == Kind.PROTECTED) && !ours) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** True where the city itself has built: its castle and the plots that are done. */
    private boolean cityOwn(Cell c) {
        return layout.castle().contains(c)
                || layout.plots().stream().anyMatch(p -> p.contains(c) && built.containsKey(p.id()));
    }

    // ------------------------------------------------------------------ the city wall

    private Outcome wallSection(int part, boolean build) {
        Map<Cell, WallSpot> section = wall.get(part - WALL_PARTS);
        Map<Cell, Integer> ground = new HashMap<>();
        int high = wallBases.get(part);
        for (Map.Entry<Cell, WallSpot> e : section.entrySet()) {
            Cell c = e.getKey();
            int x = x0 + c.x();
            int z = z0 + c.z();
            Blocked foreign = foreign(c.x(), c.z(), c.x(), c.z());
            if (foreign != null) {
                return new Outcome(0, foreign);
            }
            Surface s = surface(c);
            if (s == null || s.y() - high > maxCut) {
                return new Outcome(0, new Blocked("the land is far too steep for the city wall", x, z));
            }
            boolean gate = e.getValue().part() == WallPart.GATE; // the street runs through there
            if (gate && !reached.contains(c)) {
                return new Outcome(0, badStreets.getOrDefault(c, new Blocked("no street leads to the city gate", x, z)));
            }
            if (!gate && !pavable(s)) {
                return new Outcome(0, new Blocked("something is built in the way of the city wall", x, z));
            }
            int y = s.y();
            while (high - y < MAX_WALL_DEPTH && kind(x, y, z) == Kind.LIQUID) {
                y--;
            }
            if (high - y >= MAX_WALL_DEPTH) {
                return new Outcome(0, new Blocked("the ground or water is too deep for the city wall", x, z));
            }
            ground.put(c, Math.min(y, high));
        }
        if (!build) {
            return new Outcome(high, null);
        }
        demolish(part);
        Set<Cell> all = new HashSet<>();
        wall.forEach(s -> all.addAll(s.keySet()));
        int top = high + WALL_HEIGHT;
        for (Map.Entry<Cell, WallSpot> e : section.entrySet()) {
            Cell c = e.getKey();
            WallSpot spot = e.getValue();
            int g = ground.get(c);
            if (spot.part() != WallPart.GATE) {
                int land = surface(c).y();
                clearTrees(x0 + c.x(), land + 1, z0 + c.z());
                for (int y = high + 1; y <= land; y++) {
                    air(c, y); // dug into a hill
                }
            }
            switch (spot.part()) {
                case GATE -> column(c, high + 5, spot.outer() ? top + 1 : top);
                case FACE -> column(c, g, top + 1);
                case WALK -> column(c, g, top);
                case TOWER -> column(c, g, top + TOWER_RISE);
                case TOWER_INSIDE -> {
                    column(c, g, high);
                    set(c, top, style.planks(), StructureRotation.NONE);
                    set(c, top + TOWER_RISE, style.planks(), StructureRotation.NONE);
                }
            }
            if (Math.floorMod(c.x() + c.z(), 2) == 0) {
                if (spot.outer()) {
                    column(c, top + 2, top + 2);
                } else if (spot.part() == WallPart.TOWER) {
                    column(c, top + TOWER_RISE + 1, top + TOWER_RISE + 1);
                }
            }
            if (spot.part() == WallPart.TOWER) {
                towerDoors(c, spot.anchor(), top, high, all);
            }
        }
        WallSpot any = section.values().iterator().next();
        if (any.part() == WallPart.TOWER || any.part() == WallPart.TOWER_INSIDE) {
            furnishTower(any.anchor(), high, top);
        }
        section.keySet().forEach(this::fillBehindWall);
        return new Outcome(high, null);
    }

    /** Brings the strip between the last buildings and the wall to the city's level. */
    private void fillBehindWall(Cell c) {
        int stripX = layout.reachX(WALL_INSIDE) + 1;
        int stripZ = layout.reachZ(WALL_INSIDE) + 1;
        for (int[] d : SIDES) {
            Cell strip = new Cell(c.x() + d[0], c.z() + d[1]);
            int ax = Math.abs(strip.x());
            int az = Math.abs(strip.z());
            boolean inside = ax == stripX && az <= stripZ || az == stripZ && ax <= stripX;
            Surface s = inside && !layout.streets().containsKey(strip) ? surface(strip) : null;
            if (s == null || !pavable(s)) {
                continue;
            }
            int y = wallGrade.at(strip);
            if (s.y() == y || !clearTrees(x0 + strip.x(), s.y() + 1, z0 + strip.z())) {
                continue;
            }
            for (int h = s.y(); h > y; h--) {
                air(strip, h);
            }
            for (int h = s.y(); h < y; h++) {
                set(strip, h, "dirt", StructureRotation.NONE);
            }
            set(strip, y, "grass_block", StructureRotation.NONE);
        }
    }

    /** Opens a tower's shell where the wall walk runs into it, and on the ground towards the city. */
    private void towerDoors(Cell c, Cell tower, int top, int ground, Set<Cell> all) {
        int dx = c.x() - tower.x();
        int dz = c.z() - tower.z();
        if (dx != 0 && dz != 0) {
            return;
        }
        if (all.contains(new Cell(c.x() + Integer.signum(dx), c.z() + Integer.signum(dz)))) {
            air(c, top + 1);
            air(c, top + 2);
        }
        Cell in = inward(tower);
        if (dx == 2 * in.x() && dz == 2 * in.z()) {
            air(c, ground + 1);
            air(c, ground + 2);
        }
    }

    /** One step from a wall tower towards the city. */
    private Cell inward(Cell tower) {
        boolean eastWest = Math.abs(tower.x()) == layout.reachX(CityLayout.WALL_LEVEL) - 3;
        return eastWest ? new Cell(-Integer.signum(tower.x()), 0) : new Cell(0, -Integer.signum(tower.z()));
    }

    private void furnishTower(Cell tower, int ground, int top) {
        Cell in = inward(tower);
        Cell ladder = new Cell(tower.x() - in.x(), tower.z() - in.z());
        String facing = in.x() > 0 ? "east" : in.x() < 0 ? "west" : in.z() > 0 ? "south" : "north";
        for (int y = ground + 1; y <= top; y++) {
            set(ladder, y, "ladder[facing=" + facing + "]", StructureRotation.NONE);
        }
        set(tower, top - 1, "lantern[hanging=true]", StructureRotation.NONE);
        set(tower, top + TOWER_RISE - 1, "lantern[hanging=true]", StructureRotation.NONE);
    }

    // ------------------------------------------------------------------ placing blocks

    private void column(Cell c, int from, int to) {
        for (int y = from; y <= to; y++) {
            set(c, y, style.stone(), StructureRotation.NONE);
        }
    }

    private void air(Cell c, int y) {
        Block b = world.getBlockAt(x0 + c.x(), y, z0 + c.z());
        doomed.remove(b);
        b.setType(Material.AIR, false);
    }

    private void set(Cell c, int y, String block, StructureRotation turn) {
        Block b = world.getBlockAt(x0 + c.x(), y, z0 + c.z());
        doomed.remove(b);
        b.setBlockData(data(block, turn), false);
    }

    private static BlockData data(String block, StructureRotation turn) {
        return BLOCKS.computeIfAbsent(turn + " " + block, k -> {
            BlockData data = Bukkit.createBlockData(block);
            data.rotate(turn);
            return data;
        });
    }

    private static StructureRotation rotation(GateSide front) {
        return switch (front) {
            case NORTH -> StructureRotation.NONE;
            case EAST -> StructureRotation.CLOCKWISE_90;
            case SOUTH -> StructureRotation.CLOCKWISE_180;
            case WEST -> StructureRotation.COUNTERCLOCKWISE_90;
        };
    }

    /** The middle of a part, for showing where work is going on. */
    public Location centre(int part, int floorY) {
        if (part >= WALL_PARTS) {
            Cell a = wall.get(part - WALL_PARTS).values().iterator().next().anchor();
            return new Location(world, x0 + a.x() + 0.5, y0 + WALL_HEIGHT, z0 + a.z() + 0.5);
        }
        Plot p = layout.plots().get(part);
        return new Location(world, x0 + (p.x1() + p.x2() + 1) / 2.0, floorY + 2, z0 + (p.z1() + p.z2() + 1) / 2.0);
    }
}
