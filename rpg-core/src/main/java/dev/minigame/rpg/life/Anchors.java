package dev.minigame.rpg.life;

import java.util.Optional;

/**
 * Where one NPC's routine places actually are. A routine names places as text ("home", "the baker's
 * workplace", "the tavern"); this maps those names to points. The workplace is where the NPC was
 * placed. Home is set by an admin, and the tavern is shared by the whole village. Anything unset or
 * unknown falls back to the workplace, so an NPC with no home simply stays at work.
 */
public final class Anchors {

    public static final String TAVERN = "the tavern";

    private final String homePlace;
    private final String workPlace;
    private volatile Point work;
    private volatile Point home;

    public Anchors(String homePlace, String workPlace, Point work) {
        this.homePlace = homePlace;
        this.workPlace = workPlace;
        this.work = work;
    }

    public void setHome(Point home) {
        this.home = home;
    }

    public void setWork(Point work) {
        this.work = work;
    }

    public Optional<Point> home() {
        return Optional.ofNullable(home);
    }

    public Point work() {
        return work;
    }

    /** The point for a routine {@code place}, using the village's {@code tavern} if it has one. */
    public Point resolve(String place, Optional<Point> tavern) {
        if (place.equals(homePlace) && home != null) {
            return home;
        }
        if (place.equals(TAVERN) && tavern.isPresent()) {
            return tavern.get();
        }
        return work;
    }
}
