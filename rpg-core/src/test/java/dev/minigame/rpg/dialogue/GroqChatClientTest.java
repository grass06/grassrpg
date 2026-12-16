package dev.minigame.rpg.dialogue;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GroqChatClientTest {

    @Test
    void requestBodyCarriesModelMessagesAndLimits() {
        String body = GroqChatClient.buildRequestBody("qwen/qwen3.8-27b",
                List.of(ChatMessage.system("be a baker"), ChatMessage.user("hi")), 128, 0.7);

        assertTrue(body.contains("\"model\":\"qwen/qwen3.8-27b\""));
        assertTrue(body.contains("\"max_tokens\":128"));
        assertTrue(body.contains("\"role\":\"system\""));
        assertTrue(body.contains("\"role\":\"user\""));
        assertTrue(body.contains("be a baker"));
    }

    @Test
    void extractContentPullsTheAssistantReply() {
        String json = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"  Fresh bread! \"}}]}";
        assertEquals("Fresh bread!", GroqChatClient.extractContent(json));
    }

    @Test
    void extractContentFailsClearlyWhenThereAreNoChoices() {
        assertThrows(IllegalStateException.class, () -> GroqChatClient.extractContent("{\"choices\":[]}"));
    }

    @Test
    void reasoningBlocksAreStrippedFromTheReply() {
        String content = "<think>the player greeted me, be warm</think>Fresh bread, just for you!";
        assertEquals("Fresh bread, just for you!", GroqChatClient.stripReasoning(content));
    }

    @Test
    void thoughtsCutShortAreNeverSpoken() {
        assertEquals("", GroqChatClient.stripReasoning("<think>The player wants to know"));
        assertEquals("Aye.", GroqChatClient.stripReasoning("<think>hm</think> Aye."));
    }
}
