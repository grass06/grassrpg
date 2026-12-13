package dev.minigame.rpg.dialogue;

import java.util.Objects;

/**
 * One message in an LLM chat exchange: a {@code role} ("system", "user" or "assistant") and its
 * text {@code content}. Mirrors the OpenAI/Groq chat message shape so it serializes straight into a
 * request.
 */
public record ChatMessage(String role, String content) {

    public static final String SYSTEM = "system";
    public static final String USER = "user";
    public static final String ASSISTANT = "assistant";

    public ChatMessage {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(content, "content");
    }

    public static ChatMessage system(String content) {
        return new ChatMessage(SYSTEM, content);
    }

    public static ChatMessage user(String content) {
        return new ChatMessage(USER, content);
    }

    public static ChatMessage assistant(String content) {
        return new ChatMessage(ASSISTANT, content);
    }
}
