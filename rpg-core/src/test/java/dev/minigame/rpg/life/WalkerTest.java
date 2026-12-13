package dev.minigame.rpg.life;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WalkerTest {

    @Test
    void stepsTowardTheTargetByAtMostTheStride() {
        Point next = Walker.step(new Point(0, 64, 0), new Point(10, 64, 0), 4.0);
        assertEquals(4.0, next.x(), 1e-9);
        assertEquals(0.0, next.z(), 1e-9);
    }

    @Test
    void arrivesExactlyWhenWithinOneStride() {
        Point target = new Point(3, 70, 4); // 5 blocks away horizontally
        assertEquals(target, Walker.step(new Point(0, 64, 0), target, 6.0));
    }

    @Test
    void heightIsInterpolatedAlongTheWay() {
        Point next = Walker.step(new Point(0, 60, 0), new Point(8, 68, 0), 4.0);
        assertEquals(64.0, next.y(), 1e-9, "halfway across, halfway up");
    }

    @Test
    void diagonalStepsKeepTheStrideLength() {
        Point next = Walker.step(new Point(0, 64, 0), new Point(30, 64, 40), 5.0);
        assertEquals(5.0, Math.hypot(next.x(), next.z()), 1e-9);
    }

    @Test
    void arrivedMeansWithinHalfABlock() {
        assertTrue(Walker.arrived(new Point(0, 64, 0), new Point(0.3, 64, 0.3)));
        assertFalse(Walker.arrived(new Point(0, 64, 0), new Point(2, 64, 0)));
    }
}
