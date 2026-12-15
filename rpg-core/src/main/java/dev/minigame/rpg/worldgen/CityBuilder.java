package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.CityLayout.Plot;
import dev.minigame.rpg.worldgen.CityLayout.WallPart;
import dev.minigame.rpg.worldgen.CityLayout.WallSpot;
import dev.minigame.rpg.worldgen.Site.Surface;
import dev.minigame.rpg.worldgen.SiteSurvey.Kind;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.structure.StructureRotation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Puts a {@link CityLayout} into the world, one part at a time. A part is a building or a stretch of
 * city wall, known by its number. Buildings stand level with their own street and streets follow the
 * ground, so a city fits land a single flat plan wouldn't. Nothing players have made is ever
 * replaced: a part that would need that is reported as {@link Blocked} instead.
 */
public final class CityBuilder {

    /** Wall sections are numbered from here, buildings from 0. */
    public static final int WALL_PARTS = 1000;
    private static final int WALL_HEIGHT = 6;
    private static final int TOWER_RISE = 5;
    private static final int MAX_WALL_DEPTH = 8;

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
    private final Set<Integer> built;
    private final List<Map<Cell, WallSpot>> wall;

    /**
     * @param y     floor level of the castle
     * @param built the parts that stand already
     */
    public CityBuilder(World world, int x, int y, int z, CityLayout layout, Style style, Land land, Set<Integer> built) {
        this.world = world;
        this.x0 = x;
        this.y0 = y;
        this.z0 = z;
        this.layout = layout;
        this.style = style;
        this.land = land;
        this.built = built;
        this.wall = layout.wallSections();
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

    /** Why {@code part} can't be built right now, or null if it can. */
    public Blocked check(int part) {
        return (part >= WALL_PARTS ? wallSection(part, false) : plot(layout.plots().get(part), false)).blocked;
    }

    /** Builds {@code part}, unless something is in the way. */
    public Outcome build(int part) {
        return part >= WALL_PARTS ? wallSection(part, true) : plot(layout.plots().get(part), true);
    }

    // ------------------------------------------------------------------ the castle

    /** Why the castle can't stand here, or null if it can. */
    public Blocked checkCastle() {
        Plot p = layout.castle();
        Blocked foreign = foreign(p.x1() - Site.MARGIN, p.z1() - Site.MARGIN, p.x2() + Site.MARGIN, p.z2() + Site.MARGIN);
        return foreign != null ? foreign : blocked(surveyCastle(p));
    }

    private SiteSurvey.Result surveyCastle(Plot p) {
        return Site.survey(world, x0 + p.x1() - Site.MARGIN, z0 + p.z1() - Site.MARGIN, x0 + p.x2() + Site.MARGIN,
                z0 + p.z2() + Site.MARGIN, y0, Castle.HEIGHT);
    }

    public void buildCastle() {
        Plot p = layout.castle();
        Site.level(world, y0, surveyCastle(p));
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
        // The floor goes level with the ground along the street.
        int[] front = new int[p.width()];
        for (int i = 0; i < front.length; i++) {
            Cell c = p.place(i, 0);
            Surface s = Site.surface(world, x0 + c.x(), z0 + c.z(), y0);
            if (s == null) {
                return new Outcome(0, new Blocked("the land is far too steep", x0 + c.x(), z0 + c.z()));
            }
            front[i] = s.y();
        }
        Arrays.sort(front);
        int floorY = front[front.length / 2] + 1;
        Design d = layout.design(p, style);
        int height = 1 + d.blocks().keySet().stream().mapToInt(Pos::y).max().orElse(0);
        SiteSurvey.Result survey = Site.survey(world, x0 + p.x1(), z0 + p.z1(), x0 + p.x2(), z0 + p.z2(), floorY, height);
        Blocked problem = blocked(survey);
        if (problem != null || !build) {
            return new Outcome(floorY, problem);
        }
        Site.level(world, floorY, survey);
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

    private static Blocked blocked(SiteSurvey.Result survey) {
        if (survey.buildable()) {
            return null;
        }
        SiteSurvey.Spot spot = survey.nearest();
        String reason = switch (spot.problem()) {
            case HILL -> "the ground rises more than " + SiteSurvey.MAX_RISE + " blocks";
            case DROP -> "there's a hole or water more than " + SiteSurvey.MAX_DIP + " blocks deep";
            case FLOODED -> "there's water or lava above the ground";
            case BUILT_ON -> "something is built or planted there";
        };
        return new Blocked(reason, spot.x(), spot.z());
    }

    private Blocked foreign(int x1, int z1, int x2, int z2) {
        for (int cx = (x0 + x1) >> 4; cx <= (x0 + x2) >> 4; cx++) {
            for (int cz = (z0 + z1) >> 4; cz <= (z0 + z2) >> 4; cz++) {
                if (!land.ours(cx, cz)) {
                    return new Blocked("it isn't your kingdom's land (use /kingdom claim there)", cx * 16 + 8, cz * 16 + 8);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ streets

    /** The street spots of a city at {@code level}, with the height each should be paved at. */
    public Map<Cell, Integer> planStreets(int level) {
        Map<Cell, Surface> ground = new HashMap<>();
        layout.streets().forEach((c, at) -> {
            if (at <= level && land.ours((x0 + c.x()) >> 4, (z0 + c.z()) >> 4)) {
                Surface s = Site.surface(world, x0 + c.x(), z0 + c.z(), y0);
                if (s != null) {
                    ground.put(c, s);
                }
            }
        });
        Map<Cell, Integer> plan = new LinkedHashMap<>();
        for (Cell c : layout.streets().keySet()) {
            Surface s = ground.get(c);
            if (s == null || !pavable(s)) {
                continue; // paved already, or someone's
            }
            List<Integer> near = new ArrayList<>(); // evens out single bumps
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Surface n = ground.get(new Cell(c.x() + dx, c.z() + dz));
                    if (n != null) {
                        near.add(n.y());
                    }
                }
            }
            near.sort(null);
            int y = near.get(near.size() / 2);
            plan.put(c, s.kind() == Kind.LIQUID || Math.abs(y - s.y()) > 2 ? s.y() : y);
        }
        return plan;
    }

    private static boolean pavable(Surface s) {
        return s.kind() == Kind.GROUND || s.kind() == Kind.LIQUID;
    }

    /** Paves one spot of street at height {@code y}, clearing plants and trees and bridging water. */
    public void pave(Cell c, int y) {
        int x = x0 + c.x();
        int z = z0 + c.z();
        Surface s = Site.surface(world, x, z, y0);
        if (s == null || !pavable(s) || !clearTrees(x, s.y() + 1, z)) {
            return;
        }
        for (int cut = s.y(); cut > y; cut--) {
            world.getBlockAt(x, cut, z).setType(Material.AIR, false);
        }
        for (int fill = s.y() + 1; fill < y; fill++) {
            world.getBlockAt(x, fill, z).setType(Material.DIRT, false);
        }
        List<String> stones = style.street();
        int pick = Math.floorMod((x * 73856093 ^ z * 19349663) >> 3, stones.size());
        set(c, y, s.kind() == Kind.LIQUID ? style.planks() : stones.get(pick), StructureRotation.NONE);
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
                if (cityOwn(new Cell(x + dx - x0, z + dz - z0))) {
                    continue;
                }
                for (int dy = 0; dy < 5; dy++) {
                    Block b = world.getBlockAt(x + dx, y + dy, z + dz);
                    Kind kind = Site.kind(b);
                    if ((kind == Kind.BUILT || kind == Kind.PROTECTED) && !style.street().contains(b.getType().getKey().getKey())) {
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
                || layout.plots().stream().anyMatch(p -> p.contains(c) && built.contains(p.id()));
    }

    // ------------------------------------------------------------------ the city wall

    private Outcome wallSection(int part, boolean build) {
        Map<Cell, WallSpot> section = wall.get(part - WALL_PARTS);
        Map<Cell, Integer> ground = new HashMap<>();
        int high = Integer.MIN_VALUE;
        for (Map.Entry<Cell, WallSpot> e : section.entrySet()) {
            Cell c = e.getKey();
            int x = x0 + c.x();
            int z = z0 + c.z();
            Blocked foreign = foreign(c.x(), c.z(), c.x(), c.z());
            if (foreign != null) {
                return new Outcome(0, foreign);
            }
            Surface s = Site.surface(world, x, z, y0);
            if (s == null) {
                return new Outcome(0, new Blocked("the land is far too steep", x, z));
            }
            boolean gate = e.getValue().part() == WallPart.GATE; // the street runs through there
            if (!gate && !pavable(s)) {
                return new Outcome(0, new Blocked("something is built there", x, z));
            }
            int y = s.y();
            while (s.kind() == Kind.LIQUID && Site.kind(world.getBlockAt(x, y, z)) == Kind.LIQUID) {
                if (--y < s.y() - MAX_WALL_DEPTH) {
                    return new Outcome(0, new Blocked("the water is too deep for a wall", x, z));
                }
            }
            ground.put(c, y);
            high = Math.max(high, s.y());
        }
        if (!build) {
            return new Outcome(0, null);
        }
        Set<Cell> all = new HashSet<>();
        wall.forEach(s -> all.addAll(s.keySet()));
        int top = high + WALL_HEIGHT;
        for (Map.Entry<Cell, WallSpot> e : section.entrySet()) {
            Cell c = e.getKey();
            WallSpot spot = e.getValue();
            int g = ground.get(c);
            clearTrees(x0 + c.x(), g + 1, z0 + c.z());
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
        return new Outcome(0, null);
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
        world.getBlockAt(x0 + c.x(), y, z0 + c.z()).setType(Material.AIR, false);
    }

    private void set(Cell c, int y, String block, StructureRotation turn) {
        world.getBlockAt(x0 + c.x(), y, z0 + c.z()).setBlockData(data(block, turn), false);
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
