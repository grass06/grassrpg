package dev.minigame.rpg.dialogue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A short, bounded transcript of one player-NPC conversation. Only the most recent {@code maxTurns}
 * messages are kept (a turn being one message, player or NPC), so prompts stay small and cheap while
 * the NPC still "remembers" the current exchange. Oldest messages fall off once the cap is reached.
 *
 * <p>Not thread-safe on its own; a conversation belongs to a single player and is touched from the
 * dialogue flow for that player.
 */
public final class ConversationHistory {

    private final int maxMessages;
    private final Deque<ChatMessage> messages = new ArrayDeque<>();

    /** @param maxTurns how many recent messages to retain (must be positive) */
    public ConversationHistory(int maxTurns) {
        if (maxTurns <= 0) {
            throw new IllegalArgumentException("maxTurns must be positive");
        }
        this.maxMessages = maxTurns;
    }

    public void add(ChatMessage message) {
        messages.addLast(message);
        while (messages.size() > maxMessages) {
            messages.removeFirst();
        }
    }

    public List<ChatMessage> messages() {
        return new ArrayList<>(messages);
    }

    public int size() {
        return messages.size();
    }

    public void clear() {
        messages.clear();
    }
}
