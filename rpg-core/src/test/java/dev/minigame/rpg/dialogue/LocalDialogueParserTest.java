package dev.minigame.rpg.dialogue;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LocalDialogueParserTest {

    private final LocalDialogueParser parser = new LocalDialogueParser();
    private final NpcPersona mabel =
            new NpcPersona("Mabel", "village baker", "warm", "quiet village");

    @Test
    void greetingsGetAWelcomeNamingTheNpc() {
        for (String greet : new String[] {"hi", "Hello", "hey there", "greetings"}) {
            Optional<String> r = parser.tryRespond(mabel, greet);
            assertTrue(r.isPresent(), greet);
            assertTrue(r.get().contains("Mabel"));
        }
    }

    @Test
    void farewellsGetAGoodbye() {
        assertTrue(parser.tryRespond(mabel, "bye").isPresent());
        assertTrue(parser.tryRespond(mabel, "goodbye!").isPresent());
    }

    @Test
    void identityQuestionsAreAnswered() {
        Optional<String> r = parser.tryRespond(mabel, "who are you?");
        assertTrue(r.isPresent());
        assertTrue(r.get().contains("village baker"));
    }

    @Test
    void openEndedQuestionsAreLeftToTheLlm() {
        assertTrue(parser.tryRespond(mabel, "what do you think of the king's new tax?").isEmpty());
        assertTrue(parser.tryRespond(mabel, "tell me about the war").isEmpty());
    }
}
