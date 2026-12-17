package dev.minigame.rpg.carriage;

import dev.minigame.rpg.economy.Money;

import java.util.List;

/**
 * The carriages there are. Places are in blocks from the middle of the body at ground level, facing
 * +Z with +X to the left; wheels and {@link #poleAt} must match {@code tools/gen_carriages.py}.
 */
public enum CarriageKind {

    CART("Cart", Money.of(0, 0, 20, 0), 3, 0.30, 2.6, 2.0, List.of(new Place(0, 0, 0)), 2.2,
            List.of(new Place(0.32, 1.3, 0.5), new Place(-0.32, 1.3, 0.5), new Place(0.35, 0.96, -0.95), new Place(-0.35, 0.96, -0.95)),
            List.of(new Wheel("cart_wheel", 0.9, 0.62, -0.3), new Wheel("cart_wheel", -0.9, 0.62, -0.3))),
    COACH("Coach", Money.of(0, 1, 0, 0), 6, 0.40, 3.3, 2.6, List.of(new Place(0.55, 0, 0), new Place(-0.55, 0, 0)), 2.75,
            List.of(new Place(0.3, 1.4, 0.95), new Place(-0.3, 1.4, 0.95), new Place(0.34, 1.1, -0.45), new Place(-0.34, 1.1, -0.45)),
            List.of(new Wheel("coach_wheel_rear", 0.9, 0.56, -0.85), new Wheel("coach_wheel_rear", -0.9, 0.56, -0.85),
                    new Wheel("coach_wheel_front", 0.9, 0.46, 1.0), new Wheel("coach_wheel_front", -0.9, 0.46, 1.0)));

    public record Place(double x, double y, double z) {
    }

    /** A wheel stands on the ground, so {@code radius} is also the height of its hub. */
    public record Wheel(String model, double x, double radius, double z) {
    }

    private final String displayName;
    private final Money price;
    private final int cargoRows;
    private final double speed;
    private final double reach;
    private final double height;
    private final List<Place> team;
    private final double poleAt;
    private final List<Place> seats;
    private final List<Wheel> wheels;

    CarriageKind(String displayName, Money price, int cargoRows, double speed, double reach, double height, List<Place> team,
                 double poleAt, List<Place> seats, List<Wheel> wheels) {
        this.displayName = displayName;
        this.price = price;
        this.cargoRows = cargoRows;
        this.speed = speed;
        this.reach = reach;
        this.height = height;
        this.team = team;
        this.poleAt = poleAt;
        this.seats = seats;
        this.wheels = wheels;
    }

    public String displayName() {
        return displayName;
    }

    public Money price() {
        return price;
    }

    public int cargoRows() {
        return cargoRows;
    }

    /** Blocks a tick at a trot. */
    public double speed() {
        return speed;
    }

    /** From the middle of the body to the middle of the horses. */
    public double reach() {
        return reach;
    }

    public double height() {
        return height;
    }

    /** Where each horse goes, from the middle of the team. */
    public List<Place> team() {
        return team;
    }

    public double poleAt() {
        return poleAt;
    }

    /** The first is the driver's. */
    public List<Place> seats() {
        return seats;
    }

    public List<Wheel> wheels() {
        return wheels;
    }

    public String model() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
