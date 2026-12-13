package dev.minigame.rpg.dialogue;

import java.util.List;

/**
 * A provider-agnostic chat completion client: given a list of {@link ChatMessage}s, return the
 * assistant's reply text. Implementations (e.g. {@link GroqChatClient}) talk to a specific API;
 * swapping providers is a matter of swapping the implementation. May throw on network or API error
 * — callers are expected to fall back gracefully.
 */
public interface ChatClient {

    String complete(List<ChatMessage> messages) throws Exception;
}
