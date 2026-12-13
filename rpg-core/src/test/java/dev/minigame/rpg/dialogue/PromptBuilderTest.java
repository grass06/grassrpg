package dev.minigame.rpg.dialogue;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PromptBuilderTest {

    private static final NpcPersona MABEL =
            new NpcPersona("Mabel", "village baker", "warm and chatty", "The harvest was poor this year.");

    @Test
    void systemPromptNamesTheNpcAndItsRole() {
        String sys = PromptBuilder.systemPrompt(MABEL);
        assertTrue(sys.contains("Mabel"));
        assertTrue(sys.contains("village baker"));
        assertTrue(sys.contains("harvest was poor"), "world context included");
    }

    @Test
    void buildPutsSystemFirstHistoryInMiddleAndPlayerLast() {
        List<ChatMessage> history = List.of(
                ChatMessage.user("hello"),
                ChatMessage.assistant("Well met!"));
        List<ChatMessage> msgs = PromptBuilder.build(MABEL, history, "got any bread?");

        assertEquals(ChatMessage.SYSTEM, msgs.get(0).role());
        assertEquals("hello", msgs.get(1).content());
        assertEquals("Well met!", msgs.get(2).content());
        ChatMessage last = msgs.get(msgs.size() - 1);
        assertEquals(ChatMessage.USER, last.role());
        assertEquals("got any bread?", last.content());
    }

    @Test
    void buildToleratesNullHistory() {
        List<ChatMessage> msgs = PromptBuilder.build(MABEL, null, "hi");
        assertEquals(2, msgs.size());
        assertEquals(ChatMessage.SYSTEM, msgs.get(0).role());
        assertEquals(ChatMessage.USER, msgs.get(1).role());
    }
}
