package dev.minigame.rpg.dialogue;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DialogueServiceTest {

    private final NpcPersona mabel =
            new NpcPersona("Mabel", "village baker", "warm", "quiet village");

    @Test
    void trivialIntentsAreAnsweredLocallyWithoutCallingTheLlm() {
        AtomicInteger calls = new AtomicInteger();
        ChatClient spy = msgs -> {
            calls.incrementAndGet();
            return "llm reply";
        };
        DialogueService svc = new DialogueService(new LocalDialogueParser(), spy, null);

        String reply = svc.respond(mabel, List.of(), "hello");
        assertTrue(reply.contains("Mabel"));
        assertEquals(0, calls.get(), "greeting handled locally, LLM untouched");
    }

    @Test
    void openEndedMessagesGoToTheLlm() {
        ChatClient stub = msgs -> "The king's tax is a burden, if you ask me.";
        DialogueService svc = new DialogueService(new LocalDialogueParser(), stub, null);

        String reply = svc.respond(mabel, List.of(), "what about the king's tax?");
        assertEquals("The king's tax is a burden, if you ask me.", reply);
    }

    @Test
    void anLlmFailureFallsBackToAGenericInCharacterLine() {
        ChatClient boom = msgs -> {
            throw new RuntimeException("rate limited");
        };
        DialogueService svc = new DialogueService(new LocalDialogueParser(), boom, null);

        String reply = svc.respond(mabel, List.of(), "tell me a long story");
        assertFalse(reply.isBlank());
        assertTrue(reply.contains("baker"), "stays in character");
    }

    @Test
    void withNoLlmConfiguredOpenEndedMessagesStillGetAReply() {
        DialogueService svc = new DialogueService(new LocalDialogueParser(), null, null);
        String reply = svc.respond(mabel, List.of(), "what is the meaning of life?");
        assertFalse(reply.isBlank());
    }

    @Test
    void aBlankLlmReplyFallsBackRatherThanReturningEmpty() {
        ChatClient blank = msgs -> "   ";
        DialogueService svc = new DialogueService(new LocalDialogueParser(), blank, null);
        String reply = svc.respond(mabel, List.of(), "ramble please");
        assertFalse(reply.isBlank());
    }
}
