package dev.minigame.rpg.dialogue;

import java.util.Objects;

/**
 * Who an NPC is, for the purpose of talking. Compiled into the system prompt by {@link PromptBuilder}
 * and also used by {@link LocalDialogueParser} for offline canned lines.
 *
 * @param name        the NPC's name, e.g. "Mabel"
 * @param role        their job/role, e.g. "village baker"
 * @param personality a few words of temperament, e.g. "warm, chatty, a little nosy"
 * @param context     one or two lines of world context the NPC may draw on
 */
public record NpcPersona(String name, String role, String personality, String context) {

    public NpcPersona {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(personality, "personality");
        Objects.requireNonNull(context, "context");
    }
}
