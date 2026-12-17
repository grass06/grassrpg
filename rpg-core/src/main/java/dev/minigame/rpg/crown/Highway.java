package dev.minigame.rpg.crown;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Roads between the cities of a kingdom, worked out from the lie of the land alone: around hills and
 * lakes rather than over them, never steeper than a carriage can climb, and over rivers on bridges.
 */
public final class Highway {

    private static final int STEP = 8;
    /** How far a road may wander outside the box its two ends make. */
    private static final int DETOUR = 200;
    private static final int MAX_NODES = 40_000;
    private static final double HALF_WIDTH = 2.3;
    private static final double SLOPE = 0.34;
    private static final int LAMP_EVERY = 36;
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** Land to stay out of: a city from its middle to its outskirts. */
    public record Town(int x, int z, int reachX, int reachZ) {

        boolean contains(double px, double pz, int margin) {
            return Math.abs(px - x) <= reachX + margin && Math.abs(pz - z) <= reachZ + margin;
        }

        /** Where its avenues end, outside its gates. */
        List<int[]> gates() {
            return List.of(new int[] {x + reachX + 1, z}, new int[] {x - reachX - 1, z}, new int[] {x, z + reachZ + 1}, new int[] {x, z - reachZ - 1});
        }
    }

    public record Cell(int x, int z) {
    }

    /**
     * A block of road.
     *
     * @param y      height of the road's surface
     * @param bridge over water, so it's a deck rather than the ground
     * @param edge   at its side, where a bridge has a railing
     * @param lamp   not road at all, but a lamp beside it
     */
    public record Stone(int y, boolean bridge, boolean edge, boolean lamp) {
    }

    private record Node(int gx, int gz, double cost, double guess) {
    }

    private Highway() {
    }

    /** Which towns to connect with which, as pairs of their numbers: everyone to whoever is nearest of those already on the road. */
    public static List<int[]> network(List<Town> towns) {
        List<int[]> pairs = new ArrayList<>();
        Set<Integer> on = new HashSet<>(Set.of(0));
        while (on.size() < towns.size()) {
            int[] best = null;
            double bestFar = Double.MAX_VALUE;
            for (int i : on) {
                for (int j = 0; j < towns.size(); j++) {
                    double far = Math.hypot(towns.get(i).x - towns.get(j).x, towns.get(i).z - towns.get(j).z);
                    if (!on.contains(j) && far < bestFar) {
                        bestFar = far;
                        best = new int[] {i, j};
                    }
                }
            }
            pairs.add(best);
            on.add(best[1]);
        }
        return pairs;
    }

    /** All the roads of a kingdom, block by block. */
    public static Map<Cell, Stone> build(List<Town> towns, Lay lay) {
        Map<Cell, Stone> out = new LinkedHashMap<>();
        for (int[] pair : network(towns)) {
            List<double[]> line = line(towns.get(pair[0]), towns.get(pair[1]), towns, lay);
            if (!line.isEmpty()) {
                pave(line, towns, lay, out);
            }
        }
        return out;
    }

    /** The middle of the road, a point every block or so, or nothing if there's no way. */
    static List<double[]> line(Town from, Town to, List<Town> towns, Lay lay) {
        int[] a = nearest(from, to.x, to.z);
        int[] b = nearest(to, a[0], a[1]);
        a = nearest(from, b[0], b[1]);
        // A few blocks straight out of each gate, so the road meets the avenue square on.
        int[] a2 = away(from, a);
        int[] b2 = away(to, b);
        List<int[]> way = search(a2, b2, towns, lay);
        if (way.isEmpty()) {
            return List.of();
        }
        List<double[]> line = new ArrayList<>();
        line.add(new double[] {a[0] + 0.5, a[1] + 0.5});
        way.forEach(p -> line.add(new double[] {p[0] + 0.5, p[1] + 0.5}));
        line.add(new double[] {b[0] + 0.5, b[1] + 0.5});
        List<double[]> smooth = line;
        for (int i = 0; i < 3; i++) {
            smooth = cutCorners(smooth);
        }
        List<double[]> even = new ArrayList<>();
        for (int i = 0; i + 1 < smooth.size(); i++) {
            double[] p = smooth.get(i);
            double[] q = smooth.get(i + 1);
            int parts = Math.max(1, (int) Math.ceil(Math.hypot(q[0] - p[0], q[1] - p[1])));
            for (int s = 0; s < parts; s++) {
                even.add(new double[] {p[0] + (q[0] - p[0]) * s / parts, p[1] + (q[1] - p[1]) * s / parts});
            }
        }
        even.add(smooth.get(smooth.size() - 1));
        return even;
    }

    private static int[] nearest(Town t, int x, int z) {
        return Collections.min(t.gates(), java.util.Comparator.comparingDouble(g -> Math.hypot(g[0] - x, g[1] - z)));
    }

    private static int[] away(Town t, int[] gate) {
        return new int[] {gate[0] + 10 * Integer.signum(gate[0] - t.x), gate[1] + 10 * Integer.signum(gate[1] - t.z)};
    }

    private static List<double[]> cutCorners(List<double[]> line) {
        List<double[]> out = new ArrayList<>();
        out.add(line.get(0));
        for (int i = 0; i + 1 < line.size(); i++) {
            double[] p = line.get(i);
            double[] q = line.get(i + 1);
            out.add(new double[] {p[0] * 0.75 + q[0] * 0.25, p[1] * 0.75 + q[1] * 0.25});
            out.add(new double[] {p[0] * 0.25 + q[0] * 0.75, p[1] * 0.25 + q[1] * 0.75});
        }
        out.add(line.get(line.size() - 1));
        return out;
    }

    /** A* over a coarse grid that starts at {@code a}. */
    private static List<int[]> search(int[] a, int[] b, List<Town> towns, Lay lay) {
        int x1 = Math.min(a[0], b[0]) - DETOUR;
        int x2 = Math.max(a[0], b[0]) + DETOUR;
        int z1 = Math.min(a[1], b[1]) - DETOUR;
        int z2 = Math.max(a[1], b[1]) + DETOUR;
        Map<Cell, Double> best = new HashMap<>();
        Map<Cell, Cell> before = new HashMap<>();
        Map<Cell, Integer> heights = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(java.util.Comparator.comparingDouble(Node::guess));
        open.add(new Node(0, 0, 0, Math.hypot(a[0] - b[0], a[1] - b[1])));
        best.put(new Cell(0, 0), 0.0);
        Set<Cell> done = new HashSet<>();
        while (!open.isEmpty() && done.size() < MAX_NODES) {
            Node n = open.poll();
            Cell at = new Cell(n.gx, n.gz);
            if (!done.add(at)) {
                continue;
            }
            int x = a[0] + n.gx * STEP;
            int z = a[1] + n.gz * STEP;
            if (Math.abs(x - b[0]) <= STEP && Math.abs(z - b[1]) <= STEP) {
                List<int[]> way = new ArrayList<>(List.of(b));
                for (Cell c = before.get(at); c != null; c = before.get(c)) {
                    way.add(new int[] {a[0] + c.x * STEP, a[1] + c.z * STEP});
                }
                Collections.reverse(way);
                return way;
            }
            int h = height(at, x, z, heights, lay);
            for (int[] d : WAYS) {
                Cell next = new Cell(n.gx + d[0], n.gz + d[1]);
                int nx = x + d[0] * STEP;
                int nz = z + d[1] * STEP;
                if (nx < x1 || nx > x2 || nz < z1 || nz > z2 || done.contains(next) || towns.stream().anyMatch(t -> t.contains(nx, nz, 5))) {
                    continue;
                }
                int nh = height(next, nx, nz, heights, lay);
                if (nh == Lay.NOWHERE) {
                    continue;
                }
                double length = Math.hypot(d[0], d[1]) * STEP;
                boolean wet = nh < Lay.WATER;
                double climb = Math.abs(Math.max(nh, Lay.WATER + 1) - Math.max(h, Lay.WATER + 1));
                double cost = n.cost + length * (wet ? 3 : 1) + climb * climb * 1.2;
                if (cost < best.getOrDefault(next, Double.MAX_VALUE)) {
                    best.put(next, cost);
                    before.put(next, at);
                    open.add(new Node(next.x, next.z, cost, cost + Math.hypot(nx - b[0], nz - b[1])));
                }
            }
        }
        return List.of();
    }

    private static int height(Cell c, int x, int z, Map<Cell, Integer> heights, Lay lay) {
        return heights.computeIfAbsent(c, k -> lay.built(x, z, 4) ? Lay.NOWHERE : lay.height(x, z));
    }

    private static void pave(List<double[]> line, List<Town> towns, Lay lay, Map<Cell, Stone> out) {
        int n = line.size();
        int[] land = new int[n];
        for (int i = 0; i < n; i++) {
            int h = lay.height((int) Math.floor(line.get(i)[0]), (int) Math.floor(line.get(i)[1]));
            land[i] = h == Lay.NOWHERE ? Lay.WATER : h;
        }
        double[] level = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            int count = 0;
            for (int j = Math.max(0, i - 5); j <= Math.min(n - 1, i + 5); j++) {
                sum += Math.max(land[j], Lay.WATER + 1);
                count++;
            }
            level[i] = sum / count;
        }
        // Halfway between the road that only cuts and the one that only fills, neither steeper than allowed.
        double[] low = level.clone();
        double[] high = level.clone();
        for (int i = 1; i < n; i++) {
            low[i] = Math.min(low[i], low[i - 1] + SLOPE);
            high[i] = Math.max(high[i], high[i - 1] - SLOPE);
        }
        for (int i = n - 2; i >= 0; i--) {
            low[i] = Math.min(low[i], low[i + 1] + SLOPE);
            high[i] = Math.max(high[i], high[i + 1] - SLOPE);
        }
        Map<Cell, Double> nearest = new HashMap<>();
        Map<Cell, Stone> mine = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            double[] p = line.get(i);
            int y = Math.max(Lay.WATER + 1, (int) Math.round((low[i] + high[i]) / 2));
            for (int x = (int) Math.floor(p[0] - 3); x <= p[0] + 3; x++) {
                for (int z = (int) Math.floor(p[1] - 3); z <= p[1] + 3; z++) {
                    double far = Math.hypot(x + 0.5 - p[0], z + 0.5 - p[1]);
                    Cell c = new Cell(x, z);
                    if (far <= HALF_WIDTH && far < nearest.getOrDefault(c, Double.MAX_VALUE) && !inTown(towns, x, z)) {
                        nearest.put(c, far);
                        int here = lay.height(x, z);
                        mine.put(c, new Stone(y, here < Lay.WATER || y - here > 5, far > HALF_WIDTH - 0.75, false));
                    }
                }
            }
        }
        for (int i = LAMP_EVERY / 2; i + 1 < n; i += LAMP_EVERY) {
            double[] p = line.get(i);
            double[] q = line.get(i + 1);
            double length = Math.max(0.01, Math.hypot(q[0] - p[0], q[1] - p[1]));
            int side = i / LAMP_EVERY % 2 == 0 ? 1 : -1;
            int x = (int) Math.floor(p[0] - (q[1] - p[1]) / length * 3.6 * side);
            int z = (int) Math.floor(p[1] + (q[0] - p[0]) / length * 3.6 * side);
            int here = lay.height(x, z);
            int y = (int) Math.round((low[i] + high[i]) / 2);
            if (here >= Lay.WATER && Math.abs(here - y) <= 3 && !inTown(towns, x, z)) {
                mine.putIfAbsent(new Cell(x, z), new Stone(here, false, false, true));
            }
        }
        // Where two roads meet, the one that was there first stays.
        mine.forEach((c, s) -> out.merge(c, s, (old, now) -> old.lamp ? now : old));
    }

    private static boolean inTown(List<Town> towns, int x, int z) {
        return towns.stream().anyMatch(t -> t.contains(x, z, 0));
    }
}
