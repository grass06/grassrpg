package dev.minigame.rpg.carriage;

/**
 * How a carriage moves. The horses go where they're steered, and the body follows them like any
 * trailer does. Nothing here ever falls: the horses refuse a drop or a wall instead of taking it.
 * Yaws are Minecraft's, in degrees, with 0 facing +Z and growing to the right.
 */
final class Drive {

    private static final double SPEED_UP = 0.012;
    private static final double SLOW_DOWN = 0.03;
    private static final double BACKING = 0.09;
    private static final double GALLOP = 1.4;
    private static final double TURN = 3.2;
    /** How far the horses can turn away from the body. */
    private static final double BEND = 55;
    /** From the middle of the body to where the ground under its front and back is measured. */
    private static final double BASE = 0.85;
    private static final double HALF_BODY = 0.8;
    private static final double HALF_HORSE = 0.5;
    private static final double OVER_STEPS = 1.15;

    private final double reach;
    private final double top;
    private final double speed;
    private final double teamHalf;
    private double x;
    private double z;
    private double yaw;
    private double teamYaw;
    private double frontY;
    private double backY;
    private double teamY;
    private double going;
    private double travelled;
    private boolean refused;

    Drive(CarriageKind kind, double x, double y, double z, double yaw) {
        this.reach = kind.reach();
        this.top = kind.height();
        this.speed = kind.speed();
        this.teamHalf = kind.team().stream().mapToDouble(CarriageKind.Place::x).max().orElse(0);
        this.x = x;
        this.z = z;
        this.yaw = yaw;
        this.teamYaw = yaw;
        this.frontY = this.backY = this.teamY = y;
    }

    private static double sin(double yaw) {
        return -Math.sin(Math.toRadians(yaw));
    }

    private static double cos(double yaw) {
        return Math.cos(Math.toRadians(yaw));
    }

    static double wrap(double degrees) {
        double d = degrees % 360;
        return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    /** Finds its feet where it was put down; false if there's no room for it here. */
    boolean settle(Ground g) {
        double front = g.height(x + BASE * sin(yaw), z + BASE * cos(yaw), y());
        double back = g.height(x - BASE * sin(yaw), z - BASE * cos(yaw), y());
        double team = front;
        for (double ahead = BASE; ahead < reach && !Double.isNaN(team); ) { // feels its way up or down a slope
            ahead = Math.min(reach, ahead + 0.5);
            team = g.height(x + ahead * sin(yaw), z + ahead * cos(yaw), team);
        }
        if (Double.isNaN(front + back + team)) {
            return false;
        }
        frontY = front;
        backY = back;
        teamY = team;
        return bodyFits(g) && teamFits(g);
    }

    /**
     * One tick of driving.
     *
     * @param ahead  1 forward, -1 back, 0 to let them stop
     * @param steer  1 right, -1 left
     * @param gallop faster, going forward
     * @return true if anything moved
     */
    boolean step(int ahead, int steer, boolean gallop, Ground g) {
        refused = false;
        double wanted = ahead > 0 ? speed * (gallop ? GALLOP : 1) * g.pace(x, y(), z) : ahead < 0 ? -BACKING : 0;
        going = wanted > going ? Math.min(wanted, going + (going < 0 ? SLOW_DOWN : SPEED_UP)) : Math.max(wanted, going - SLOW_DOWN);
        if (Math.abs(going) < 1e-6 && steer == 0) {
            return false;
        }
        double[] before = {x, z, yaw, teamYaw, frontY, backY, teamY};
        boolean bodyFit = bodyFits(g);
        boolean teamFit = teamFits(g);
        if (going >= 0) {
            double bend = wrap(teamYaw + steer * TURN - yaw);
            teamYaw = yaw + Math.max(-BEND, Math.min(BEND, bend));
            double tx = before[0] + reach * sin(yaw) + going * sin(teamYaw);
            double tz = before[1] + reach * cos(yaw) + going * cos(teamYaw);
            if (going > 0) {
                yaw = Math.toDegrees(Math.atan2(-(tx - x), tz - z));
            }
            x = tx - reach * sin(yaw);
            z = tz - reach * cos(yaw);
        } else {
            yaw = wrap(yaw - steer * TURN * 0.4);
            teamYaw = yaw + wrap(teamYaw - yaw) * 0.85;
            x += going * sin(yaw);
            z += going * cos(yaw);
        }
        yaw = wrap(yaw);
        teamYaw = wrap(teamYaw);
        // One that's already stuck in something may always work itself loose.
        if (!stand(g) || bodyFit && !bodyFits(g) || teamFit && !teamFits(g)) {
            refused = Math.abs(going) > 0.02;
            x = before[0];
            z = before[1];
            yaw = before[2];
            teamYaw = before[3];
            frontY = before[4];
            backY = before[5];
            teamY = before[6];
            going = 0;
            return false;
        }
        travelled += going;
        return true;
    }

    private boolean stand(Ground g) {
        double front = g.height(x + BASE * sin(yaw), z + BASE * cos(yaw), frontY);
        double back = g.height(x - BASE * sin(yaw), z - BASE * cos(yaw), backY);
        double team = g.height(teamX(), teamZ(), teamY);
        if (Double.isNaN(front + back + team) || Math.abs(front - back) > 2.2) {
            return false;
        }
        frontY = front;
        backY = back;
        teamY = team;
        return true;
    }

    private boolean bodyFits(Ground g) {
        double floor = Math.max(frontY, backY);
        return g.clear(x, z, HALF_BODY, Math.min(floor, y() + 0.5) + OVER_STEPS, y() + top);
    }

    private boolean teamFits(Ground g) {
        for (double side = -teamHalf; side <= teamHalf; side += Math.max(teamHalf, 1)) {
            if (!g.clear(teamX() + side * cos(teamYaw), teamZ() - side * sin(teamYaw), HALF_HORSE, teamY + OVER_STEPS, teamY + 1.9)) {
                return false;
            }
        }
        return true;
    }

    /** The horses wouldn't go on this tick. */
    boolean refused() {
        return refused;
    }

    double x() {
        return x;
    }

    double y() {
        return (frontY + backY) / 2;
    }

    double z() {
        return z;
    }

    double yaw() {
        return yaw;
    }

    /** Degrees the front points down. */
    double pitch() {
        return Math.toDegrees(Math.atan2(backY - frontY, 2 * BASE));
    }

    double teamX() {
        return x + reach * sin(yaw);
    }

    double teamZ() {
        return z + reach * cos(yaw);
    }

    double teamY() {
        return teamY;
    }

    double teamYaw() {
        return teamYaw;
    }

    double going() {
        return going;
    }

    /** Blocks rolled in all, for turning the wheels. */
    double travelled() {
        return travelled;
    }
}
