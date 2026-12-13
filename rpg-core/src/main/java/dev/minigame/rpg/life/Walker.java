package dev.minigame.rpg.life;

/**
 * Straight-line walking for routine NPCs: each step moves up to a stride toward the target across the
 * ground, interpolating height so the runtime only needs to snap the result to the nearest floor.
 * Village distances are short and anchors are placed by hand, so no pathfinding is attempted.
 */
public final class Walker {

    /** Within this horizontal distance an NPC counts as having arrived. */
    public static final double ARRIVAL_RADIUS = 0.5;

    private Walker() {
    }

    public static Point step(Point from, Point to, double stride) {
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        double dist = Math.hypot(dx, dz);
        if (dist <= stride || dist == 0) {
            return to;
        }
        double f = stride / dist;
        return new Point(from.x() + dx * f, from.y() + (to.y() - from.y()) * f, from.z() + dz * f);
    }

    public static boolean arrived(Point at, Point target) {
        return Math.hypot(target.x() - at.x(), target.z() - at.z()) <= ARRIVAL_RADIUS;
    }
}
