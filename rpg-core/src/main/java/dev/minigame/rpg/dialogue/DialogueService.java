package dev.minigame.rpg.dialogue;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Orchestrates a single player turn of NPC dialogue, hybrid-style:
 * <ol>
 *   <li>the {@link LocalDialogueParser} answers trivial intents (greeting/farewell/identity)
 *       instantly and offline;</li>
 *   <li>otherwise, if an LLM is configured and usable, ask it (in character, with recent history);</li>
 *   <li>if the LLM is off or errors, fall back to the parser, then to a generic in-character line.</li>
 * </ol>
 * An NPC therefore always answers, and the server never blocks on the network — call {@link #respond}
 * off the main thread. This class holds no per-player state; the caller owns the
 * {@link ConversationHistory}.
 */
public final class DialogueService {

    private final LocalDialogueParser parser;
    private final ChatClient client; // may be null when no LLM is configured
    private final Logger logger;

    public DialogueService(LocalDialogueParser parser, ChatClient client, Logger logger) {
        this.parser = parser;
        this.client = client;
        this.logger = logger;
    }

    /**
     * Produce the NPC's reply to {@code playerMessage}. {@code history} is the recent transcript for
     * context (may be empty); it is not mutated here.
     */
    public String respond(NpcPersona persona, List<ChatMessage> history, String playerMessage) {
        // 1) cheap offline intents first
        Optional<String> local = parser.tryRespond(persona, playerMessage);
        if (local.isPresent()) {
            return local.get();
        }
        // 2) the LLM, when available
        if (client != null) {
            try {
                String reply = client.complete(PromptBuilder.build(persona, history, playerMessage));
                if (reply != null && !reply.isBlank()) {
                    return reply.trim();
                }
            } catch (Exception e) {
                if (logger != null) {
                    logger.warning("NPC dialogue LLM call failed, falling back: " + e.getMessage());
                }
            }
        }
        // 3) last resort — stay in character, never go silent
        return genericFallback(persona);
    }

    private String genericFallback(NpcPersona persona) {
        return "Hm, I'm not sure what to say to that. I've a " + persona.role()
                + "'s work to be getting on with.";
    }
}
