package dev.minigame.rpg.carriage;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.DoubleBinaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class DriveTest {

    /** Land whose height is given for every block. */
    private static Ground land(DoubleBinaryOperator height) {
        return new Ground() {
            private double at(double x, double z) {
                return height.applyAsDouble(Math.floor(x), Math.floor(z));
            }

            @Override
            public double height(double x, double z, double fromY) {
                double h = at(x, z);
                return h > fromY + STEP_UP || h < fromY - STEP_DOWN ? Double.NaN : h;
            }

            @Override
            public boolean clear(double x, double z, double half, double bottom, double top) {
                for (double cx = Math.floor(x - half); cx < x + half; cx++) {
                    for (double cz = Math.floor(z - half); cz < z + half; cz++) {
                        if (at(cx, cz) > bottom) {
                            return false;
                        }
                    }
                }
                return true;
            }

            @Override
            public double pace(double x, double y, double z) {
                return 1;
            }
        };
    }

    private static final Ground FLAT = land((x, z) -> 0);

    private static Drive drive(CarriageKind kind, int ticks, int ahead, int steer, Ground g) {
        Drive d = new Drive(kind, 0.5, 0, 0.5, 0);
        assertTrue(d.settle(g));
        for (int i = 0; i < ticks; i++) {
            d.step(ahead, steer, false, g);
        }
        return d;
    }

    @Test
    void itDrivesStraightAheadAndComesToAStop() {
        Drive d = drive(CarriageKind.CART, 100, 1, 0, FLAT);
        assertEquals(0.5, d.x(), 1e-6);
        assertTrue(d.z() > 20, "got to " + d.z());
        assertEquals(CarriageKind.CART.speed(), d.going(), 1e-9);
        for (int i = 0; i < 40; i++) {
            d.step(0, 0, false, FLAT);
        }
        assertEquals(0, d.going());
        assertFalse(d.step(0, 0, false, FLAT), "nothing moves once it stands");
    }

    @Test
    void steeringRightTurnsItRightAndTheBodyFollowsTheHorses() {
        for (CarriageKind kind : CarriageKind.values()) {
            Drive d = drive(kind, 60, 1, 1, FLAT);
            assertTrue(d.yaw() > 30 || d.yaw() < 0, kind + " faces " + d.yaw());
            assertEquals(kind.reach(), Math.hypot(d.teamX() - d.x(), d.teamZ() - d.z()), 1e-6);
            assertTrue(Math.abs(Drive.wrap(d.teamYaw() - d.yaw())) <= 55.001);
        }
        Drive slight = new Drive(CarriageKind.CART, 0, 0, 0, 0);
        for (int i = 0; i < 30; i++) {
            slight.step(1, i < 10 ? 1 : 0, false, FLAT);
        }
        assertTrue(slight.x() < 0, "right of south is west");
    }

    @Test
    void itTurnsRoundWithinAStreetsWidthOrSo() {
        Drive d = new Drive(CarriageKind.COACH, 0, 0, 0, 0);
        double far = 0;
        for (int i = 0; i < 400; i++) {
            d.step(1, 1, false, FLAT);
            far = Math.max(far, Math.hypot(d.x(), d.z()));
        }
        assertTrue(far < 12, "a full circle took " + far);
    }

    @Test
    void itClimbsHillsAStepAtATime() {
        Drive d = drive(CarriageKind.COACH, 200, 1, 0, land((x, z) -> Math.max(0, Math.min(10, z - 8))));
        assertEquals(10, d.y(), 1e-9);
        Drive down = drive(CarriageKind.COACH, 200, 1, 0, land((x, z) -> Math.min(0, Math.max(-10, 8 - z))));
        assertEquals(-10, down.y(), 1e-9);
    }

    @Test
    void theHorsesRefuseWallsAndCliffs() {
        for (Ground g : new Ground[] {land((x, z) -> z >= 12 ? 3 : 0), land((x, z) -> z >= 12 ? -5 : 0)}) {
            Drive d = drive(CarriageKind.CART, 200, 1, 0, g);
            assertTrue(d.teamZ() < 12, "stopped at " + d.teamZ());
            assertEquals(0, d.y());
            double at = d.z();
            for (int i = 0; i < 60; i++) {
                d.step(-1, 0, false, g);
            }
            assertTrue(d.z() < at - 2, "it can back away again");
        }
    }

    @Test
    void itFitsThroughAGateThreeWide() {
        Ground gate = land((x, z) -> z == 12 && Math.abs(x) > 1 ? 5 : 0);
        assertTrue(drive(CarriageKind.COACH, 150, 1, 0, gate).z() > 20);
    }

    @Test
    void itCannotBePutDownWhereThereIsNoRoom() {
        assertFalse(new Drive(CarriageKind.CART, 0.5, 0, 0.5, 0).settle(land((x, z) -> z >= 2 ? 4 : 0)));
    }

    @Test
    void itFindsItsFeetAgainOnASlope() {
        Drive d = new Drive(CarriageKind.COACH, 0.5, 0, 0.5, 0);
        assertTrue(d.settle(land((x, z) -> -Math.max(0, z - 1))));
        assertEquals(-2, d.teamY(), 1e-9);
    }

    @Test
    void thePackHasEveryModel() {
        Path pack = Path.of("..", "resourcepack", "assets", "grassrpg");
        for (CarriageKind k : CarriageKind.values()) {
            for (String m : new String[] {k.model(), k.model() + "_body", k.model() + "_pole"}) {
                assertTrue(Files.exists(pack.resolve("items/carriage/" + m + ".json")), m);
            }
            k.wheels().forEach(w -> assertTrue(Files.exists(pack.resolve("models/item/carriage/" + w.model() + ".json")), w.model()));
        }
    }
}
