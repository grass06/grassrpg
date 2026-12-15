package dev.minigame.rpg.life;

import dev.minigame.rpg.worldgen.Buildings.Kind;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.CityLayout.Cell;
import dev.minigame.rpg.worldgen.CityLayout.Plot;
import dev.minigame.rpg.worldgen.Design;
import dev.minigame.rpg.worldgen.Pos;
import dev.minigame.rpg.worldgen.Style;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Who lives in a city. Worked out from what has been built, so nobody has to be stored: the same city
 * always has the same people, and new buildings bring new ones. Every home holds a couple who spend
 * the day at the farms, gardens, wells and markets; every trade has its keeper; guards stand watch.
 */
public final class CityRoster {

    /** What happens when a player right-clicks someone. */
    public enum Service { TALK, TRADE, BAKE }

    /** A place in the city; {@code y} is the height to stand at, or null to go by the ground there. */
    public record Place(Cell cell, Integer y) {
    }

    /**
     * @param spouse who they're married to, or null
     * @param stays  they stand at their post day and night
     * @param gather where they spend the evening
     */
    public record Person(UUID id, String name, String role, int age, String nature, Service service,
                         Place home, Place work, Place gather, UUID spouse, boolean stays) {
    }

    private static final List<String> NAMES = List.of("Aldric", "Maren", "Tobin", "Elspeth", "Corwin", "Ysolde", "Hob",
            "Wilma", "Garrick", "Linnea", "Osric", "Petra", "Dunstan", "Rosalind", "Emeric", "Tilda", "Fenn", "Greta",
            "Leofric", "Isolde", "Barnaby", "Sunniva", "Cedric", "Matilda", "Rowan", "Hilda", "Ansel", "Brenna",
            "Ludo", "Agnes", "Percival", "Dagny", "Wendel", "Eira", "Ivo", "Johanna", "Magnus", "Clover", "Alaric",
            "Beatrix", "Odo", "Freya", "Gideon", "Nessa", "Humphrey", "Sigrid", "Jasper", "Willa", "Kester", "Odette",
            "Lambert", "Thora", "Merek", "Una", "Nestor", "Vivian", "Orin", "Wynn", "Piers", "Zelda", "Quentin",
            "Astrid", "Roland", "Bettina", "Simon", "Cecily", "Tristan", "Dorothea", "Ulric", "Edith");
    private static final List<String> NATURES = List.of("cheerful and full of gossip", "gruff but kind underneath",
            "shy, choosing every word carefully", "proud of honest work and quick to say so",
            "a dreamer who longs to see the world", "dry-witted and hard to impress",
            "warm-hearted and always offering food", "a worrier who sees bad omens everywhere",
            "boastful, with a tall tale for everything", "patient and thoughtful");

    private CityRoster() {
    }

    /**
     * @param city   something that stays the same for the life of the city, to tell its people apart
     *               from everyone else's
     * @param floorY height of the castle's floor
     * @param built  the parts that stand, with their floor heights
     */
    public static List<Person> of(String city, CityLayout layout, Style style, int floorY, int level, Map<Integer, Integer> built) {
        Random r = new Random(uuid(city).getMostSignificantBits());
        List<String> names = new ArrayList<>(NAMES);
        Collections.shuffle(names, r);
        List<Plot> plots = layout.plots().stream().filter(p -> built.containsKey(p.id())).toList();

        List<Place> evenings = evenings(layout, level, plots);
        List<Job> jobs = new ArrayList<>();
        for (Plot p : plots) {
            String role = switch (p.kind()) {
                case FARM -> "farmer";
                case GARDEN -> "gardener";
                case WELL -> "water carrier";
                case MARKET -> "porter";
                default -> null;
            };
            if (role != null) {
                List<Place> spots = spots(p, layout, style, built);
                // The merchant has the market's first spot.
                spots.subList(p.kind() == Kind.MARKET ? 1 : 0, spots.size()).forEach(spot -> jobs.add(new Job(role, spot)));
            }
        }
        // Spread each trade over the homes instead of sending a whole street to one farm.
        Collections.shuffle(jobs, new Random(r.nextLong()));

        List<Person> people = new ArrayList<>();
        // Names go by plot rather than by head count, so filling in a gap later renames nobody.
        for (Pos post : layout.castleDesign(style).spots()) {
            Place at = new Place(layout.castle().place(post.x(), post.z()), null);
            people.add(person(city, "gate" + post.x(), names, people.size(), "guard", Service.TALK, at, at, at, null, true));
        }
        int nextJob = 0;
        for (Plot p : plots) {
            List<Place> spots = spots(p, layout, style, built);
            Place first = spots.get(0);
            Place evening = evenings.isEmpty() ? first : evenings.get(people.size() % evenings.size());
            String key = "plot" + p.id();
            int number = 2 + 2 * p.id();
            switch (p.kind()) {
                case HOUSE -> {
                    UUID[] couple = {uuid(city + key + "a"), uuid(city + key + "b")};
                    for (int i = 0; i < 2; i++) {
                        Place home = spots.get(i);
                        Job job = nextJob < jobs.size() ? jobs.get(nextJob++) : new Job("weaver", home);
                        Place out = evenings.isEmpty() ? home : evenings.get(people.size() % evenings.size());
                        people.add(person(city, key + (i == 0 ? "a" : "b"), names, number + i, job.role, Service.TALK,
                                home, job.place, out, couple[1 - i], false));
                    }
                }
                case MARKET -> people.add(person(city, key, names, number, "merchant", Service.TRADE, first, first, first, null, true));
                case BAKERY -> people.add(person(city, key, names, number, "baker", Service.BAKE, first, first, first, null, true));
                case TAVERN -> people.add(person(city, key, names, number, "cook", Service.TALK, first, first, first, null, true));
                case GUARDHOUSE -> people.add(person(city, key, names, number, "guard", Service.TALK, first, first, first, null, true));
                case SMITHY -> people.add(person(city, key, names, number, "blacksmith", Service.TALK, first, first, evening, null, false));
                case CARPENTER -> people.add(person(city, key, names, number, "carpenter", Service.TALK, first, first, evening, null, false));
                case TAILOR -> people.add(person(city, key, names, number, "tailor", Service.TALK, first, first, evening, null, false));
                case CHAPEL -> people.add(person(city, key, names, number, "priest", Service.TALK, first, first, evening, null, false));
                case LIBRARY -> people.add(person(city, key, names, number, "librarian", Service.TALK, first, first, evening, null, false));
                case WELL, FARM, GARDEN -> {
                    // looked after by people from the houses
                }
            }
        }
        return people;
    }

    private record Job(String role, Place place) {
    }

    private static Person person(String city, String key, List<String> names, int index, String role, Service service,
                                 Place home, Place work, Place gather, UUID spouse, boolean stays) {
        UUID id = uuid(city + key);
        Random own = new Random(id.getLeastSignificantBits());
        String name = names.get(index % names.size()) + (index < names.size() ? "" : " the Younger");
        return new Person(id, name, role, 20 + own.nextInt(45), NATURES.get(own.nextInt(NATURES.size())), service,
                home, work, gather, spouse, stays);
    }

    private static UUID uuid(String text) {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private static List<Place> spots(Plot p, CityLayout layout, Style style, Map<Integer, Integer> built) {
        Design d = layout.design(p, style);
        return d.spots().stream().map(s -> new Place(p.place(s.x(), s.z()), built.get(p.id()) + s.y())).toList();
    }

    /** Street spots outside the tavern, where people meet in the evening; nearest first, never side by side. */
    private static List<Place> evenings(CityLayout layout, int level, List<Plot> plots) {
        Plot tavern = plots.stream().filter(p -> p.kind() == Kind.TAVERN).findFirst().orElse(null);
        if (tavern == null) {
            return List.of();
        }
        Cell door = tavern.place(tavern.width() / 2, 0);
        return layout.streets().entrySet().stream().filter(e -> e.getValue() <= level).map(Map.Entry::getKey)
                .filter(c -> Math.floorMod(c.x(), 2) == 0 && Math.floorMod(c.z(), 2) == 0)
                .sorted(Comparator.comparingInt((Cell c) -> (c.x() - door.x()) * (c.x() - door.x()) + (c.z() - door.z()) * (c.z() - door.z()))
                        .thenComparingInt(Cell::x).thenComparingInt(Cell::z))
                .limit(40).map(c -> new Place(c, null)).toList();
    }
}
