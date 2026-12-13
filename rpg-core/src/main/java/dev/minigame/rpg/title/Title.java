package dev.minigame.rpg.title;

import java.util.Objects;

/**
 * A title a player can be awarded, such as "Baker" or the one-of-a-kind "First King". A title with
 * {@code unique} set can only ever be held by a single player across the whole server; the
 * {@link TitleService} enforces that. {@code id} is the stable key (used in storage and equality);
 * {@code displayName} is what players see.
 */
public record Title(String id, String displayName, boolean unique) {

    public Title {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        if (id.isBlank()) {
            throw new IllegalArgumentException("title id must not be blank");
        }
    }
}
