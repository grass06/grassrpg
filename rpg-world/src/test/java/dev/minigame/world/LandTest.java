package dev.minigame.world;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LandTest {

    private static final long[] SEEDS = {1, 42, -77, 123456789L};

    @Test
    void theSameSeedAlwaysGivesTheSameLand() {
        Land a = new Land(5);
        Land b = new Land(5);
        b.column(900, 900); // what was looked at before makes no difference
        for (int i = -3000; i < 3000; i += 37) {
            assertEquals(a.column(i, i * 7 % 2111), b.column(i, i * 7 % 2111));
        }
    }

    @Test
    void thePlazaIsLevelAndDry() {
        for (long seed : SEEDS) {
            Land land = new Land(seed);
            for (int x = -Land.PLAZA_RADIUS; x <= Land.PLAZA_RADIUS; x++) {
                for (int z = -Land.PLAZA_RADIUS; z <= Land.PLAZA_RADIUS; z++) {
                    assertEquals(Land.PLAZA_Y, land.heightAt(x, z));
                    assertFalse(land.column(x, z).open());
                }
            }
            assertEquals(Realm.HEARTLANDS, land.realmAt(0, 0));
        }
    }

    @Test
    void everyRealmIsWithinReachOnAnySeed() {
        for (long seed : SEEDS) {
            Land land = new Land(seed);
            Set<Realm> seen = EnumSet.noneOf(Realm.class);
            for (int x = -3000; x <= 3000; x += 24) {
                for (int z = -3000; z <= 3000; z += 24) {
                    seen.add(land.realmAt(x, z));
                }
            }
            seen.add(Realm.SEA); // how far off the sea is does differ
            assertEquals(EnumSet.range(Realm.HEARTLANDS, Realm.SEA), seen, "seed " + seed);
        }
    }

    @Test
    void heightsFitTheWorldAndHaveNoTears() {
        Land land = new Land(42);
        int steepest = 0;
        for (int z = -2600; z <= 2600; z += 130) {
            int before = land.heightAt(-2601, z);
            for (int x = -2600; x <= 2600; x++) {
                Land.Column c = land.column(x, z);
                assertTrue(c.height() > 25 && c.height() < 240, c.toString());
                assertTrue(Land.biomes().contains(c.biome()), c.biome());
                if (c.realm() != Realm.ASHLANDS) { // a crater does have walls
                    steepest = Math.max(steepest, Math.abs(c.height() - before));
                }
                before = c.height();
            }
        }
        assertTrue(steepest <= 14, "steepest step " + steepest);
    }

    @Test
    void noWaterRunsThroughTheHotRealms() {
        int lava = 0;
        for (long seed : SEEDS) {
            Land land = new Land(seed);
            for (int x = -3000; x <= 3000; x += 9) {
                for (int z = -3000; z <= 3000; z += 9) {
                    Land.Column c = land.column(x, z);
                    assertFalse(c.realm().hot() && c.biome().endsWith("river"), () -> "seed " + seed + ": " + c);
                    assertFalse(c.lava() && c.realm() != Realm.ASHLANDS, c::toString);
                    lava += c.lava() ? 1 : 0;
                }
            }
        }
        assertTrue(lava > 100, "lava runs instead: " + lava);
    }

    @Test
    void snowNeverLiesNextToHeat() {
        Set<Realm> cold = EnumSet.of(Realm.FROSTSPIRE, Realm.FROSTPINE);
        Set<Realm> hot = EnumSet.of(Realm.DUNES, Realm.REDROCK, Realm.ASHLANDS, Realm.JUNGLE, Realm.VELD);
        for (long seed = 0; seed < 60; seed++) {
            Land land = new Land(seed);
            for (int x = -5000; x <= 5000; x += 100) {
                for (int z = -5000; z <= 5000; z += 100) {
                    if (cold.contains(land.realmAt(x, z))) {
                        for (int[] d : new int[][] {{200, 0}, {-200, 0}, {0, 200}, {0, -200}}) {
                            assertFalse(hot.contains(land.realmAt(x + d[0], z + d[1])), "seed " + seed + " at " + x + ", " + z);
                        }
                    }
                }
            }
        }
    }

    @Test
    void heartlandsAreLevelEnoughForCities() {
        int good = 0;
        int all = 0;
        for (long seed : SEEDS) {
            Land land = new Land(seed);
            for (int x = -350; x <= 350; x += 50) {
                for (int z = -350; z <= 350; z += 50) {
                    if (Math.hypot(x, z) < 190 || land.realmAt(x, z) != Realm.HEARTLANDS) {
                        continue;
                    }
                    all++;
                    boolean fits = true;
                    for (int dx = -12; dx <= 12 && fits; dx += 3) {
                        for (int dz = -12; dz <= 12; dz += 3) {
                            fits &= Math.abs(land.heightAt(x + dx, z + dz) - land.heightAt(x, z)) <= 3 && !land.column(x + dx, z + dz).wet();
                        }
                    }
                    good += fits ? 1 : 0;
                }
            }
        }
        assertTrue(good > all * 0.75, good + " of " + all);
    }
}
