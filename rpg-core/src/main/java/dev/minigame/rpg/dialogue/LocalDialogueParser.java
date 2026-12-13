package dev.minigame.rpg.dialogue;

import java.util.Locale;
import java.util.Optional;

/**
 * A tiny offline fallback that handles the handful of trivial, high-volume intents without spending
 * an LLM call: greetings, farewells and "who are you". It is deliberately conservative — it only
 * answers when it is confident, returning {@link Optional#empty()} for anything else so the richer
 * LLM path (or a generic line) takes over. Answers are drawn from the {@link NpcPersona} so they
 * still sound like the NPC.
 */
public final class LocalDialogueParser {

    public Optional<String> tryRespond(NpcPersona persona, String message) {
        String m = message.toLowerCase(Locale.ROOT).trim();
        // strip trailing punctuation for matching
        String stripped = m.replaceAll("[\\p{Punct}]+$", "").trim();

        if (isGreeting(stripped)) {
            return Optional.of("Well met, traveller. I'm " + persona.name() + ", the "
                    + persona.role() + ". What can I do for you?");
        }
        if (isFarewell(stripped)) {
            return Optional.of("Safe travels, friend.");
        }
        if (isIdentityQuestion(stripped)) {
            return Optional.of("I'm " + persona.name() + ", the " + persona.role() + " around here.");
        }
        return Optional.empty();
    }

    private boolean isGreeting(String m) {
        return m.equals("hi") || m.equals("hello") || m.equals("hey") || m.equals("yo")
                || m.equals("greetings") || m.equals("good day") || m.startsWith("hello ")
                || m.startsWith("hi ") || m.startsWith("hey ");
    }

    private boolean isFarewell(String m) {
        return m.equals("bye") || m.equals("goodbye") || m.equals("farewell") || m.equals("cya")
                || m.equals("see you") || m.equals("see ya") || m.equals("later");
    }

    private boolean isIdentityQuestion(String m) {
        return m.equals("who are you") || m.equals("whats your name") || m.equals("what is your name")
                || m.equals("your name") || m.equals("who are you?") || m.equals("what are you");
    }
}
