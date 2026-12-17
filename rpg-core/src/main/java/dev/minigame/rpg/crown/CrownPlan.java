package dev.minigame.rpg.crown;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Where a kingdom that was always there lies, and where its cities could stand. The world is cut into
 * squares with room for one kingdom each; what it's called and where everything goes follows from the
 * world's seed, so it's known before anybody goes there. The plan only goes by the height of the land:
 * each place comes with others to try if it turns out something is in the way.
 *
 * @param name   what the kingdom is called
 * @param cities the capital first, then the others by importance
 */
public record CrownPlan(int squareX, int squareZ, String name, List<Settlement> cities) {

    /** Blocks across a square. */
    public static final int SQUARE = 1400;
    /** Nothing is planned nearer than this to the middle of the world, where newcomers arrive. */
    public static final int CLEAR = 300;
    /** Towns lie this far from their capital at most. */
    private static final int REALM = 560;
    /** Blocks between the outskirts of two cities. */
    private static final int BETWEEN = 70;
    private static final int STEP = 8;
    private static final int OPTIONS = 6;

    /** The sorts of settlement there are. */
    public enum Size {
        CAPITAL(5, 5), CITY(5, 3), TOWN(4, 1), VILLAGE(2, 1);

        public final int level;
        /** Districts around the inner one at most; fewer if the land isn't level enough. */
        public final int districts;

        Size(int level, int districts) {
            this.level = level;
            this.districts = districts;
        }
    }

    /** A place to try, and how many outer districts seem to fit there. */
    public record Spot(int x, int z, int districts) {
    }

    /** @param spots where it could stand, the best first */
    public record Settlement(String name, Size size, List<Spot> spots) {
    }

    /** The square a block lies in; the middle of the world is the middle of square 0. */
    public static int square(int block) {
        return Math.floorDiv(block + SQUARE / 2, SQUARE);
    }

    /** The id of the kingdom of a square, which tells it from one a player has founded. */
    public static UUID id(String world, long seed, int squareX, int squareZ) {
        return UUID.nameUUIDFromBytes(("crown/" + world + "/" + seed + "/" + squareX + "/" + squareZ).getBytes(StandardCharsets.UTF_8));
    }

    /** About how far from its castle a city with so many outer districts reaches, its wall included. */
    public static int reach(int districts) {
        return 11 + 14 + districts * 13 + 6;
    }

    /** Plans the kingdom of a square. Takes a while, as it looks at all of the land there. */
    public static CrownPlan of(long seed, int squareX, int squareZ, Lay lay) {
        Random r = new Random(seed * 31 + squareX * 0x9E3779B97F4A7C15L + squareZ * 0xC2B2AE3D27D4EB4FL);
        r.nextInt();
        String name = CrownNames.realm(r);
        Set<String> taken = new HashSet<>(Set.of(name));
        Grid grid = new Grid(squareX, squareZ, lay);
        List<Settlement> cities = new ArrayList<>();
        // The seat of the kingdom keeps away from the edge, so its towns lie all around it.
        List<Spot> capital = grid.best(Size.CAPITAL, List.of(), null, r);
        if (capital.isEmpty()) {
            return new CrownPlan(squareX, squareZ, name, List.of());
        }
        cities.add(new Settlement(name, Size.CAPITAL, capital));
        Spot seat = capital.get(0);
        List<Spot> used = new ArrayList<>(List.of(seat));
        List<Size> sizes = new ArrayList<>(List.of(Size.CITY, Size.CITY, Size.TOWN, Size.TOWN, Size.TOWN));
        int villages = 3 + r.nextInt(3);
        for (int i = 0; i < villages; i++) {
            sizes.add(Size.VILLAGE);
        }
        for (Size size : sizes) {
            List<Spot> spots = grid.best(size, used, seat, r);
            if (!spots.isEmpty()) {
                used.add(spots.get(0));
                cities.add(new Settlement(CrownNames.town(r, taken), size, spots));
            }
        }
        return new CrownPlan(squareX, squareZ, name, List.copyOf(cities));
    }

    /** The heights of a square, one every {@link #STEP} blocks. */
    private static final class Grid {
        final int x0;
        final int z0;
        final int n = SQUARE / STEP;
        final int[] height = new int[n * n];
        final Lay lay;

        Grid(int squareX, int squareZ, Lay lay) {
            this.lay = lay;
            x0 = squareX * SQUARE - SQUARE / 2;
            z0 = squareZ * SQUARE - SQUARE / 2;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    height[i * n + j] = lay.height(x0 + i * STEP, z0 + j * STEP);
                }
            }
        }

        /** The best places for a settlement of this size, or none. */
        List<Spot> best(Size size, List<Spot> used, Spot seat, Random r) {
            record Scored(Spot spot, double score) {
            }
            List<Scored> all = new ArrayList<>();
            for (int i = 2; i < n; i += 3) {
                for (int j = 2; j < n; j += 3) {
                    int x = x0 + i * STEP;
                    int z = z0 + j * STEP;
                    double far = seat == null ? 0 : Math.hypot(x - seat.x, z - seat.z);
                    if (far > REALM) {
                        continue;
                    }
                    for (int districts = size.districts; districts >= 1; districts--) {
                        int reach = reach(districts);
                        int edge = Math.min(Math.min(i, n - 1 - i), Math.min(j, n - 1 - j)) * STEP;
                        if (edge < reach + 20 + (seat == null ? SQUARE / 6 : 0) || Math.max(Math.abs(x), Math.abs(z)) < CLEAR + reach
                                || used.stream().anyMatch(u -> Math.max(Math.abs(u.x - x), Math.abs(u.z - z)) < reach + reach(u.districts) + BETWEEN)) {
                            continue;
                        }
                        double rough = roughness(i, j, reach);
                        if (rough < 1) {
                            // Big beats flat, and towns would rather be near their capital than far off.
                            all.add(new Scored(new Spot(x, z, districts), rough - districts * 0.7 + far / REALM * 0.4 + r.nextDouble() * 0.4));
                            break;
                        }
                    }
                }
            }
            all.sort(Comparator.comparingDouble(Scored::score));
            List<Spot> out = new ArrayList<>();
            for (Scored s : all) {
                Spot spot = s.spot;
                if (out.size() < OPTIONS && out.stream().allMatch(o -> Math.max(Math.abs(o.x - spot.x), Math.abs(o.z - spot.z)) >= 90)
                        && !lay.built(spot.x, spot.z, reach(spot.districts) + 10)) {
                    out.add(spot);
                }
            }
            return Collections.unmodifiableList(out);
        }

        /** From 0 for a bowling green to 1 for land that's just too hilly or wet to build a city on. */
        private double roughness(int ci, int cj, int reach) {
            int mid = height[ci * n + cj];
            if (mid <= Lay.WATER) {
                return 1;
            }
            int steps = reach / STEP + 1;
            double worst = 0;
            double sum = 0;
            int wet = 0;
            int count = 0;
            for (int i = ci - steps; i <= ci + steps; i++) {
                for (int j = cj - steps; j <= cj + steps; j++) {
                    int h = height[i * n + j];
                    if (h == Lay.NOWHERE) {
                        return 1;
                    }
                    count++;
                    if (h < Lay.WATER) {
                        wet++;
                        // Bridges and foundations reach the bed of a river, but not that of a lake.
                        if (h < Lay.WATER - 12 || mid - h > 22) {
                            return 1;
                        }
                        h = Lay.WATER;
                    }
                    // What can't be made up by a street running up or down one block in two must be dug or filled.
                    double off = Math.abs(h - mid) - Math.max(0, Math.max(Math.abs(i - ci), Math.abs(j - cj)) * STEP - 14) * 0.42;
                    worst = Math.max(worst, off);
                    sum += Math.abs(h - mid);
                    for (int next : new int[] {(i + 1) * n + j, i * n + j + 1}) {
                        if (i < ci + steps && j < cj + steps && height[next] != Lay.NOWHERE
                                && Math.abs(Math.max(height[next], Lay.WATER) - h) > STEP) {
                            return 1; // a cliff
                        }
                    }
                }
            }
            if (worst > 7 || wet > count / 8) {
                return 1;
            }
            return Math.min(0.99, worst / 14 + sum / count / 40 + wet * 2.0 / count);
        }
    }
}
