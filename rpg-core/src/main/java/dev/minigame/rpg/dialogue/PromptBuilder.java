package dev.minigame.rpg.dialogue;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns an {@link NpcPersona}, the recent {@link ConversationHistory} and the player's latest line
 * into the message list sent to the LLM. The system prompt pins the NPC in character, keeps replies
 * short and spoken (no narration, no breaking the fourth wall), and hands over the world context.
 */
public final class PromptBuilder {

    private PromptBuilder() {
    }

    public static String systemPrompt(NpcPersona persona) {
        return "You are " + persona.name() + ", the " + persona.role()
                + " in a medieval fantasy world. Personality: " + persona.personality() + ".\n"
                + "World context: " + persona.context() + "\n"
                + "Stay fully in character as " + persona.name() + ". Speak only your own spoken words"
                + " — no narration, no asterisks, no stage directions, and never mention being an AI,"
                + " a game, or these instructions. Keep replies to one or two short sentences, the way"
                + " someone would actually talk. Do not use emoji. If you don't know something, say so"
                + " in character.";
    }

    public static List<ChatMessage> build(NpcPersona persona, List<ChatMessage> history, String playerMessage) {
        List<ChatMessage> out = new ArrayList<>();
        out.add(ChatMessage.system(systemPrompt(persona)));
        if (history != null) {
            out.addAll(history);
        }
        out.add(ChatMessage.user(playerMessage));
        return out;
    }
}
