package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.Buildings.Kind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The map of a city, worked out in full from the start: which land each building gets, where the
 * streets run, and at which city level everything goes up. Positions are relative to the castle in
 * the middle, so the plan knows nothing about the terrain; whoever builds it follows the ground.
 *
 * <p>Around the castle run two districts, each a street with buildings along it, crossed by four
 * avenues; the great cities of kingdoms that were always there have more. The land nearest the castle
 * gate fills up first. At the last level a wall encloses it all.
 */
public final class CityLayout {

    /** Levels at which things appear; 1 and 2 fill the inner district, 3 and 4 the outer one. */
    public static final int WALL_LEVEL = 5;
    private static final int AVENUE = 2;
    private static final int STREET = 3;
    private static final int LOT = 9;

    /** Kinds in the order plots fill up, nearest the gate first. Homes turn up between the trades. */
    private static final Kind[] INNER = {Kind.MARKET, Kind.TAVERN, Kind.HOUSE, Kind.HOUSE, Kind.FARM,
            Kind.BAKERY, Kind.WELL, Kind.HOUSE, Kind.SMITHY, Kind.HOUSE, Kind.CHAPEL, Kind.HOUSE};
    private static final Kind[] OUTER = {Kind.GUARDHOUSE, Kind.HOUSE, Kind.TAILOR, Kind.HOUSE, Kind.GARDEN,
            Kind.HOUSE, Kind.CARPENTER, Kind.HOUSE, Kind.FARM, Kind.HOUSE, Kind.HOUSE, Kind.LIBRARY,
            Kind.HOUSE, Kind.MARKET, Kind.HOUSE, Kind.HOUSE, Kind.GARDEN, Kind.HOUSE, Kind.GUARDHOUSE, Kind.HOUSE,
            Kind.FARM, Kind.HOUSE, Kind.HOUSE, Kind.WELL, Kind.HOUSE, Kind.HOUSE, Kind.FARM, Kind.HOUSE};
    /** Plots filled at level 1. */
    private static final int FIRST = 5;

    /** A spot on the map, seen from above. */
    public record Cell(int x, int z) {
    }

    /**
     * A building's land.
     *
     * @param id    stable for the life of the city
     * @param level the city level it is built at
     * @param front the side its street is on
     */
    public record Plot(int id, Kind kind, int x1, int z1, int x2, int z2, GateSide front, int level) {

        /** Length of the side on the street. */
        public int width() {
            return front == GateSide.NORTH || front == GateSide.SOUTH ? x2 - x1 + 1 : z2 - z1 + 1;
        }

        /** Where a spot of a building drawn facing north ends up on this plot. */
        public Cell place(int x, int z) {
            return switch (front) {
                case NORTH -> new Cell(x1 + x, z1 + z);
                case SOUTH -> new Cell(x2 - x, z2 - z);
                case EAST -> new Cell(x2 - z, z1 + x);
                case WEST -> new Cell(x1 + z, z2 - x);
            };
        }

        public boolean contains(Cell c) {
            return c.x >= x1 && c.x <= x2 && c.z >= z1 && c.z <= z2;
        }
    }

    public enum WallPart { FACE, WALK, GATE, TOWER, TOWER_INSIDE }

    private final int castleX;
    private final int castleZ;
    private final GateSide gate;
    private final long seed;
    /** Districts around the inner one. */
    private final int outer;
    private final int plan;
    private final List<Plot> plots;
    private final Map<Cell, Integer> streets = new LinkedHashMap<>();

    /**
     * @param castleX half the width of the castle in the middle, towers included
     * @param castleZ half its length
     * @param gate    the side the castle gate is on
     */
    public CityLayout(int castleX, int castleZ, GateSide gate, long seed) {
        this(castleX, castleZ, gate, seed, 1);
    }

    /** @param outer how many districts lie around the inner one, at least one */
    public CityLayout(int castleX, int castleZ, GateSide gate, long seed, int outer) {
        this(castleX, castleZ, gate, seed, outer, dev.minigame.rpg.kingdom.City.PLAN);
    }

    /**
     * @param plan 0 to deal plots strictly in list order, as cities laid out before were (which put
     *             each district's guardhouse in a row down the road from the gate); 1 to keep buildings of a
     *             kind from standing side by side
     */
    public CityLayout(int castleX, int castleZ, GateSide gate, long seed, int outer, int plan) {
        if (outer < 1) {
            throw new IllegalArgumentException("outer districts: " + outer);
        }
        this.outer = outer;
        this.plan = plan;
        this.castleX = castleX;
        this.castleZ = castleZ;
        this.gate = gate;
        this.seed = seed;
        this.plots = layPlots();
        layStreets();
    }

    private List<Plot> layPlots() {
        List<Plot> all = new ArrayList<>();
        int inner = STREET + 2;                                   // from the castle to the first buildings
        addDistrict(all, inner, INNER, 1);
        for (int i = 1; i <= outer; i++) {
            addDistrict(all, inner + i * (Buildings.DEPTH + STREET), OUTER, 3);
        }
        return List.copyOf(all);
    }

    private void addDistrict(List<Plot> all, int from, Kind[] kinds, int level) {
        int deep = Buildings.DEPTH;
        List<Plot> ring = new ArrayList<>();
        for (int side : new int[] {-1, 1}) {
            // Rows north and south of the castle run the full width; those east and west fill the gap between.
            for (int[] lot : split(AVENUE + 1, castleX + from + deep - 1)) {
                int x1 = side > 0 ? lot[0] : -lot[1];
                int x2 = side > 0 ? lot[1] : -lot[0];
                ring.add(new Plot(0, Kind.HOUSE, x1, -(castleZ + from + deep - 1), x2, -(castleZ + from), GateSide.SOUTH, level));
                ring.add(new Plot(0, Kind.HOUSE, x1, castleZ + from, x2, castleZ + from + deep - 1, GateSide.NORTH, level));
            }
            for (int[] lot : split(AVENUE + 1, castleZ + from - STREET - 1)) {
                int z1 = side > 0 ? lot[0] : -lot[1];
                int z2 = side > 0 ? lot[1] : -lot[0];
                ring.add(new Plot(0, Kind.HOUSE, -(castleX + from + deep - 1), z1, -(castleX + from), z2, GateSide.EAST, level));
                ring.add(new Plot(0, Kind.HOUSE, castleX + from, z1, castleX + from + deep - 1, z2, GateSide.WEST, level));
            }
        }
        Cell start = gateFront(0);
        ring.sort(Comparator.comparingInt((Plot p) -> {
            int dx = Math.clamp(start.x, p.x1, p.x2) - start.x;
            int dz = Math.clamp(start.z, p.z1, p.z2) - start.z;
            return dx * dx + dz * dz;
        }).thenComparingInt(Plot::x1).thenComparingInt(Plot::z1));
        int early = level == 1 ? FIRST : ring.size() / 2;
        List<Kind> dealt = new ArrayList<>();
        for (int i = 0; i < ring.size(); i++) {
            dealt.add(kinds[i % kinds.length]);
        }
        for (int i = 0; i < ring.size(); i++) {
            Plot p = ring.get(i);
            if (plan > 0) {
                // A building that would stand next to another of its kind swaps with the first later one that
                // won't, built at the same level if it can be; every district dealt alike had lined them up from the gate.
                int end = i < early ? Math.min(early, ring.size()) : ring.size();
                int q = fitting(all, p, dealt, i, end);
                if (q < 0) {
                    q = fitting(all, p, dealt, end, ring.size());
                }
                if (q >= 0) {
                    java.util.Collections.swap(dealt, i, q);
                }
            }
            all.add(new Plot(all.size(), dealt.get(i), p.x1, p.z1, p.x2, p.z2, p.front, i < early ? level : level + 1));
        }
    }

    /** The first of {@code dealt[from..to)} that can stand on {@code p}, or -1. */
    private static int fitting(List<Plot> placed, Plot p, List<Kind> dealt, int from, int to) {
        for (int q = from; q < to; q++) {
            if (!besideItsLike(placed, p, dealt.get(q))) {
                return q;
            }
        }
        return -1;
    }

    /** Blocks between the middles of two plots, along each axis, under which they count as side by side. */
    private static final int BESIDE = 14;

    /** True if a {@code kind} on {@code p} would stand beside one already there; houses and farms never mind. */
    private static boolean besideItsLike(List<Plot> placed, Plot p, Kind kind) {
        if (kind == Kind.HOUSE || kind == Kind.FARM) {
            return false; // fields side by side are only a bigger field
        }
        for (Plot o : placed) {
            if (o.kind == kind && Math.abs((o.x1 + o.x2) - (p.x1 + p.x2)) / 2 <= BESIDE
                    && Math.abs((o.z1 + o.z2) - (p.z1 + p.z2)) / 2 <= BESIDE) {
                return true;
            }
        }
        return false;
    }

    /** Shares out a stretch of street frontage among as many lots as fit. */
    private static List<int[]> split(int from, int to) {
        int length = to - from + 1;
        int n = Math.max(1, length / LOT);
        List<int[]> lots = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lots.add(new int[] {from + length * i / n, from + length * (i + 1) / n - 1});
        }
        return lots;
    }

    /** The spot {@code steps} blocks in front of the castle gate. */
    private Cell gateFront(int steps) {
        return switch (gate) {
            case NORTH -> new Cell(0, -castleZ - 1 - steps);
            case SOUTH -> new Cell(0, castleZ + 1 + steps);
            case EAST -> new Cell(castleX + 1 + steps, 0);
            case WEST -> new Cell(-castleX - 1 - steps, 0);
        };
    }

    private void layStreets() {
        int deep = STREET + Buildings.DEPTH;
        int second = 2 + deep;                    // the first outer street starts here
        int town = second + outer * deep - 1;     // the last row of buildings ends here
        ring(2, 2 + deep - 1, 1);
        for (int i = 1; i <= outer; i++) {
            ring(2 + i * deep, 2 + (i + 1) * deep - 1, 3);
        }
        Cell g = gateFront(0);
        int end = town + 6; // through the city wall and out
        for (int[] d : new int[][] {{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            boolean main = Integer.signum(g.x) == d[0] && Integer.signum(g.z) == d[1];
            for (int t = 1; t <= end; t++) {
                int level = t < second ? main ? 1 : 2 : t <= town ? 3 : WALL_LEVEL;
                for (int w = -AVENUE; w <= AVENUE; w++) {
                    street(d[0] * (castleX + t) + (d[0] == 0 ? w : 0), d[1] * (castleZ + t) + (d[1] == 0 ? w : 0), level);
                }
            }
        }
    }

    /** A street around the castle {@code from} blocks out, its north and south sides running on to {@code arm}. */
    private void ring(int from, int arm, int level) {
        for (int i = from; i < from + STREET; i++) {
            for (int x = -(castleX + arm); x <= castleX + arm; x++) {
                street(x, -(castleZ + i), level);
                street(x, castleZ + i, level);
            }
            for (int z = -(castleZ + i); z <= castleZ + i; z++) {
                street(-(castleX + i), z, level);
                street(castleX + i, z, level);
            }
        }
    }

    private void street(int x, int z, int level) {
        streets.merge(new Cell(x, z), level, Math::min);
    }

    /** The castle's own ground, as a plot the castle design can be placed on. */
    public Plot castle() {
        return new Plot(-1, Kind.GUARDHOUSE, -castleX, -castleZ, castleX, castleZ, gate, 1);
    }

    /** The castle itself, drawn like any other building. */
    public Design castleDesign(Style style) {
        Plot p = castle();
        int halfWide = p.width() / 2;
        int halfDeep = gate == GateSide.NORTH || gate == GateSide.SOUTH ? castleZ : castleX;
        Design d = Castle.design(halfWide, halfDeep, style);
        Map<Pos, String> blocks = new LinkedHashMap<>();
        d.blocks().forEach((pos, block) -> blocks.put(new Pos(pos.x() + halfWide, pos.y(), pos.z() + halfDeep), block));
        return new Design(blocks, Map.of(), halfWide,
                d.spots().stream().map(pos -> new Pos(pos.x() + halfWide, pos.y(), pos.z() + halfDeep)).toList());
    }

    public List<Plot> plots() {
        return plots;
    }

    /** Every street spot with the city level it is paved at. */
    public Map<Cell, Integer> streets() {
        return streets;
    }

    /** What goes up on a plot. */
    public Design design(Plot p, Style style) {
        return Buildings.design(p.kind, p.width(), style, seed * 31 + p.id);
    }

    /** How far the city reaches east and west of its centre at this level. */
    public int reachX(int level) {
        return castleX + reach(level);
    }

    /** How far the city reaches north and south of its centre at this level. */
    public int reachZ(int level) {
        return castleZ + reach(level);
    }

    private int reach(int level) {
        int inner = 1 + STREET + Buildings.DEPTH;
        int town = inner + outer * (STREET + Buildings.DEPTH);
        return level < 3 ? inner : level < WALL_LEVEL ? town : town + 6;
    }

    /**
     * A column of the city wall.
     *
     * @param outer  on the side facing the countryside
     * @param anchor the middle of the stretch or tower it belongs to; each is built in one go, at one height
     */
    public record WallSpot(WallPart part, boolean outer, Cell anchor) {
    }

    /** The city wall seen from above: three thick, with towers at its corners and beside its gates. */
    public Map<Cell, WallSpot> wall() {
        int wx = castleX + reach(3) + 3;
        int wz = castleZ + reach(3) + 3;
        Map<Cell, WallSpot> wall = new LinkedHashMap<>();
        for (int i = -1; i <= 1; i++) {
            for (int x = -(wx + i); x <= wx + i; x++) {
                wall.put(new Cell(x, -(wz + i)), stretch(x, new Cell(anchor(x), -wz), i == 1));
                wall.put(new Cell(x, wz + i), stretch(x, new Cell(anchor(x), wz), i == 1));
            }
            for (int z = -(wz + i); z <= wz + i; z++) {
                wall.put(new Cell(-(wx + i), z), stretch(z, new Cell(-wx, anchor(z)), i == 1));
                wall.put(new Cell(wx + i, z), stretch(z, new Cell(wx, anchor(z)), i == 1));
            }
        }
        int beside = AVENUE + 3;
        for (int s : new int[] {-1, 1}) {
            for (int t : new int[] {-1, 1}) {
                tower(wall, s * wx, t * wz);
                tower(wall, s * beside, t * wz);
                tower(wall, s * wx, t * beside);
            }
        }
        return wall;
    }

    private static WallSpot stretch(int along, Cell anchor, boolean outer) {
        return new WallSpot(Math.abs(along) <= AVENUE ? WallPart.GATE : outer ? WallPart.FACE : WallPart.WALK, outer, anchor);
    }

    /** The gateway is one stretch, the rest of a side is cut into stretches of six. */
    private static int anchor(int along) {
        return Math.abs(along) <= AVENUE ? 0 : Integer.signum(along) * ((Math.abs(along) - AVENUE - 1) / 6 * 6 + AVENUE + 4);
    }

    private static void tower(Map<Cell, WallSpot> wall, int x, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean shell = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
                wall.put(new Cell(x + dx, z + dz),
                        new WallSpot(shell ? WallPart.TOWER : WallPart.TOWER_INSIDE, false, new Cell(x, z)));
            }
        }
    }

    /** The stretches and towers of the wall, each with its columns, in building order. */
    public List<Map<Cell, WallSpot>> wallSections() {
        // A stretch's anchor can coincide with a tower's, so towers are kept apart.
        Map<List<Object>, Map<Cell, WallSpot>> sections = new LinkedHashMap<>();
        wall().forEach((cell, spot) -> sections.computeIfAbsent(
                List.of(spot.anchor, spot.part == WallPart.TOWER || spot.part == WallPart.TOWER_INSIDE),
                k -> new LinkedHashMap<>()).put(cell, spot));
        return List.copyOf(sections.values());
    }

    /**
     * Ground people can walk on once {@code built} plots stand: the streets up to {@code level} and
     * the way from each building's entrance to the spots inside it.
     */
    public java.util.Set<Cell> walkable(int level, java.util.Collection<Integer> built, Style style) {
        java.util.Set<Cell> cells = new java.util.HashSet<>();
        streets.forEach((cell, at) -> {
            if (at <= level) {
                cells.add(cell);
            }
        });
        for (Plot p : plots) {
            if (!built.contains(p.id)) {
                continue;
            }
            Design d = design(p, style);
            for (Pos spot : d.spots()) {
                for (int z = 0; z <= spot.z(); z++) {
                    cells.add(p.place(d.entrance(), z));
                }
                for (int x = Math.min(spot.x(), d.entrance()); x <= Math.max(spot.x(), d.entrance()); x++) {
                    cells.add(p.place(x, spot.z()));
                }
            }
        }
        return cells;
    }
}
