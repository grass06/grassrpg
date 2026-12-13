package dev.minigame.rpg.title;

import java.util.List;
import java.util.Optional;

/**
 * The registry of titles GrassRPG knows about. New titles are declared here so the rest of the
 * plugin can refer to them by a constant rather than by a loose string.
 */
public final class Titles {

    /**
     * Awarded once, ever, to the founder of the very first kingdom established on the server. A
     * unique title: only one player can hold it, and once taken it cannot pass to anyone else.
     */
    public static final Title FIRST_KING = new Title("first_king", "First King", true);

    private static final List<Title> ALL = List.of(FIRST_KING);

    private Titles() {
    }

    public static List<Title> all() {
        return ALL;
    }

    public static Optional<Title> byId(String id) {
        return ALL.stream().filter(t -> t.id().equals(id)).findFirst();
    }
}
