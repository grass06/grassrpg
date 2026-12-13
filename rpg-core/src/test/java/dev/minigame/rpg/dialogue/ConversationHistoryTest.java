package dev.minigame.rpg.dialogue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConversationHistoryTest {

    @Test
    void keepsOnlyTheMostRecentMessages() {
        ConversationHistory h = new ConversationHistory(3);
        h.add(ChatMessage.user("one"));
        h.add(ChatMessage.assistant("two"));
        h.add(ChatMessage.user("three"));
        h.add(ChatMessage.assistant("four"));

        assertEquals(3, h.size());
        assertEquals("two", h.messages().get(0).content(), "oldest dropped");
        assertEquals("four", h.messages().get(2).content());
    }

    @Test
    void clearEmptiesHistory() {
        ConversationHistory h = new ConversationHistory(5);
        h.add(ChatMessage.user("hi"));
        h.clear();
        assertEquals(0, h.size());
        assertTrue(h.messages().isEmpty());
    }

    @Test
    void capMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new ConversationHistory(0));
    }
}
