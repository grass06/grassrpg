package dev.minigame.rpg.crown;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Names for kingdoms that were always there, their cities and whoever rules them. */
public final class CrownNames {

    private static final List<String> REALM_START = List.of("Val", "Eld", "Dor", "Mar", "Thal", "Bryn", "Cael", "Nor", "Ost",
            "Ral", "Sar", "Tor", "Vel", "Wes", "Ald", "Bel", "Dra", "Fen", "Gal", "Hal", "Ist", "Kal", "Lor", "Myr", "Aven",
            "Carn", "Ered", "Rhov");
    private static final List<String> REALM_END = List.of("doria", "mark", "wyn", "gard", "heim", "oria", "reach", "moor",
            "land", "avia", "thia", "stead", "dale", "arion", "enia", "holm", "mere", "wold");
    private static final List<String> TOWN_START = List.of("Ash", "Oak", "Stone", "River", "King's", "High", "Black", "White",
            "Red", "Amber", "Silver", "Iron", "Wolf", "Raven", "Hart", "Thorn", "Mill", "Fair", "Green", "Winter", "Summer",
            "Copper", "Eagle", "Elm", "Frost", "Gold", "Honey", "Lark", "Marsh", "North", "South", "Swan");
    private static final List<String> TOWN_END = List.of("ford", "ton", "bury", "haven", "field", "watch", "bridge", "gate",
            "wick", "brook", "hollow", "well", "cross", "port", "crest", "barrow", "combe", "stead");
    private static final List<String> KINGS = List.of("Aldous", "Baldric", "Godfrey", "Leopold", "Osmund", "Reynard",
            "Sigismund", "Theobald", "Wulfric", "Edmund", "Halvard", "Cyneric");
    private static final List<String> QUEENS = List.of("Adelheid", "Brunhild", "Eleanor", "Gunnora", "Isabeau", "Maud",
            "Philippa", "Rowena", "Theodora", "Wilhelmina", "Aethelflaed", "Ingrid");

    private CrownNames() {
    }

    public static String realm(Random r) {
        return pick(REALM_START, r) + pick(REALM_END, r);
    }

    /** A name for a city that none of {@code taken} has; it's added to them. */
    public static String town(Random r, Set<String> taken) {
        while (true) {
            String start = pick(TOWN_START, r);
            String end = pick(TOWN_END, r);
            String name = start.endsWith("'s") ? start + " " + Character.toUpperCase(end.charAt(0)) + end.substring(1) : start + end;
            if (taken.add(name)) {
                return name;
            }
        }
    }

    /** Who sits on the throne of the kingdom with this id. */
    public static String ruler(UUID kingdom) {
        Random r = new Random(kingdom.getLeastSignificantBits());
        return r.nextBoolean() ? "King " + pick(KINGS, r) : "Queen " + pick(QUEENS, r);
    }

    private static String pick(List<String> from, Random r) {
        return from.get(r.nextInt(from.size()));
    }
}
