package dev.minigame.rpg.worldgen;

import dev.minigame.rpg.worldgen.Buildings.Kind;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BuildingsTest {

    private static final Style STYLE = Style.of(Palettes.forSeed(0));

    private static boolean passable(String block) {
        return block == null || block.contains("carpet") || block.contains("_door") || block.contains("pressure_plate")
                || Set.of("poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "pink_tulip", "short_grass").contains(block);
    }

    @Test
    void everyBuildingStaysOnItsLot() {
        for (Kind kind : Kind.values()) {
            for (int width = Buildings.MIN_WIDTH; width <= 17; width++) {
                for (long seed = 0; seed < 12; seed++) {
                    for (Pos p : Buildings.design(kind, width, STYLE, seed).blocks().keySet()) {
                        assertTrue(p.x() >= 0 && p.x() < width && p.z() >= 0 && p.z() < Buildings.DEPTH,
                                kind + " width " + width + " sticks out at " + p);
                    }
                }
            }
        }
    }

    @Test
    void peopleCanWalkInAndStandAtEverySpot() {
        for (Kind kind : Kind.values()) {
            for (int width = Buildings.MIN_WIDTH; width <= 17; width++) {
                for (long seed = 0; seed < 12; seed++) {
                    Design d = Buildings.design(kind, width, STYLE, seed);
                    assertFalse(d.spots().isEmpty());
                    for (Pos spot : d.spots()) {
                        for (int z = 0; z <= spot.z(); z++) {
                            free(d, d.entrance(), z, kind, width);
                        }
                        for (int x = Math.min(spot.x(), d.entrance()); x <= Math.max(spot.x(), d.entrance()); x++) {
                            free(d, x, spot.z(), kind, width);
                        }
                    }
                }
            }
        }
    }

    private static void free(Design d, int x, int z, Kind kind, int width) {
        for (int y = 0; y <= 1; y++) {
            String block = d.blocks().get(new Pos(x, y, z));
            assertTrue(passable(block), kind + " width " + width + ": " + block + " in the way at " + x + "," + y + "," + z);
        }
        String floor = d.blocks().get(new Pos(x, -1, z));
        assertNotEquals("water", floor, kind + " path over water");
    }

    @Test
    void housesSleepTwoAndAreClosedAndLit() {
        for (int width = Buildings.MIN_WIDTH; width <= 14; width++) {
            for (long seed = 0; seed < 30; seed++) {
                Map<Pos, String> house = Buildings.design(Kind.HOUSE, width, STYLE, seed).blocks();
                assertTrue(house.values().stream().anyMatch(b -> b.contains("_bed[part=head")));
                assertTrue(house.values().stream().anyMatch(b -> b.startsWith("lantern")));
                assertTrue(house.values().stream().anyMatch(b -> b.contains("_door[half=lower")));
                assertEquals(2, Buildings.design(Kind.HOUSE, width, STYLE, seed).spots().size());
            }
        }
    }

    @Test
    void streetsAreNotAllTheSame() {
        long different = java.util.stream.LongStream.range(0, 40)
                .mapToObj(seed -> Buildings.design(Kind.HOUSE, 11, STYLE, seed).blocks()).distinct().count();
        assertTrue(different > 15, "only " + different + " kinds of house");
    }

    @Test
    void castlesStayOnTheirGroundWithAnOpenWayToTheThrone() {
        for (int halfX = 9; halfX <= 13; halfX++) {
            for (int halfZ = 9; halfZ <= 13; halfZ++) {
                Map<Pos, String> castle = Castle.design(halfX, halfZ, STYLE).blocks();
                for (Pos p : castle.keySet()) {
                    assertTrue(Math.abs(p.x()) <= halfX && Math.abs(p.z()) <= halfZ && p.y() < Castle.HEIGHT, p.toString());
                }
                for (int z = -halfZ; z <= 0; z++) {
                    assertTrue(passable(castle.get(new Pos(0, 0, z))) && passable(castle.get(new Pos(0, 1, z))),
                            "blocked at z " + z + ": " + castle.get(new Pos(0, 0, z)));
                }
            }
        }
    }
}
