package dev.minigame.rpg.plugin;

import dev.minigame.rpg.dialogue.ChatMessage;
import dev.minigame.rpg.dialogue.ConversationHistory;
import dev.minigame.rpg.dialogue.DialogueService;
import dev.minigame.rpg.dialogue.NpcPersona;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs typed player-NPC conversations. When a player is talking to an NPC, their chat is captured
 * (not broadcast), sent to the {@link DialogueService} off the main thread, and the NPC's reply is
 * delivered back on the main thread. Players leave by saying a farewell, walking away, or quitting;
 * idle conversations time out on their own.
 */
public final class ConversationManager implements Listener {

    private static final long IDLE_TIMEOUT_MS = 90_000L;
    /** Blocks a player can wander off before it counts as leaving. */
    private static final double EARSHOT = 10;

    private final Plugin plugin;
    private final DialogueService dialogue;
    private final int historyTurns;
    /** Has answers of its own to some things players say. */
    interface Desk {
        /** True if it has dealt with what was said. */
        boolean asked(Player player, UUID npc, String name, String said);
    }

    private Desk desk = (player, npc, name, said) -> false;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public ConversationManager(Plugin plugin, DialogueService dialogue, int historyTurns) {
        this.plugin = plugin;
        this.dialogue = dialogue;
        this.historyTurns = Math.max(2, historyTurns);
    }

    private static final class Session {
        final NpcPersona persona;
        final UUID npcId;
        final ConversationHistory history;
        volatile long lastActivity;
        /** True while the NPC is thinking of a reply, so they're asked one thing at a time. */
        final AtomicBoolean thinking = new AtomicBoolean();
        /** Where the player stood when it began; the NPC stays put until it ends. */
        final Location place;

        Session(NpcPersona persona, UUID npcId, int historyTurns, Location place) {
            this.place = place;
            this.persona = persona;
            this.npcId = npcId;
            this.history = new ConversationHistory(historyTurns);
            this.lastActivity = System.currentTimeMillis();
        }
    }

    void setDesk(Desk desk) {
        this.desk = desk;
    }

    public boolean isTalking(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    /** True while any player is talking to the NPC with this identity id (so it stays put). */
    public boolean isEngaged(UUID npcId) {
        for (Session s : sessions.values()) {
            if (npcId.equals(s.npcId)) {
                return true;
            }
        }
        return false;
    }

    /** Begin a conversation between the player and the given NPC persona. */
    public void start(Player player, NpcPersona persona) {
        start(player, persona, null);
    }

    /** Begin a conversation with a specific NPC, which holds still until it ends. */
    public void start(Player player, NpcPersona persona, UUID npcId) {
        sessions.put(player.getUniqueId(), new Session(persona, npcId, historyTurns, player.getLocation()));
        player.sendRichMessage("<gray><i>You strike up a conversation with <white>" + persona.name()
                + "<gray>, the " + persona.role() + ". Just type to talk — say <white>bye<gray> to leave.");
    }

    public void end(Player player) {
        if (sessions.remove(player.getUniqueId()) != null) {
            player.sendRichMessage("<gray><i>You step away from the conversation.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return; // not in a conversation — leave the message as normal chat
        }
        event.setCancelled(true); // the message is for the NPC, not global chat
        String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (message.isEmpty()) {
            return;
        }
        if (isFarewell(message)) {
            // It's over right away, or a late parting line would end whatever conversation comes next.
            sessions.remove(player.getUniqueId(), session);
            dispatch(player, session, message, true);
            return;
        }
        session.lastActivity = System.currentTimeMillis();
        if (!session.thinking.compareAndSet(false, true)) {
            Fighter.hint(player, session.persona.name() + " is still thinking...", NamedTextColor.GRAY);
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (desk.asked(player, session.npcId, session.persona.name(), message)) {
                session.thinking.set(false);
            } else {
                dispatch(player, session, message, false);
            }
        });
    }

    private void dispatch(Player player, Session session, String message, boolean closeAfter) {
        // network off the main thread; reply + state updates back on it
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            String reply = dialogue.respond(session.persona, session.history.messages(), message);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                session.thinking.set(false);
                if (!closeAfter && sessions.get(player.getUniqueId()) != session) {
                    return; // they left before the answer came
                }
                session.history.add(ChatMessage.user(message));
                session.history.add(ChatMessage.assistant(reply));
                player.sendRichMessage("<yellow>" + session.persona.name() + ": <white>" + sanitize(reply));
                if (closeAfter) {
                    player.sendRichMessage("<gray><i>You step away from the conversation.");
                }
            });
        });
    }

    public void tickTimeouts() {
        long now = System.currentTimeMillis();
        sessions.forEach((id, session) -> {
            Player who = plugin.getServer().getPlayer(id);
            if (who != null && (who.getWorld() != session.place.getWorld()
                    || who.getLocation().distance(session.place) > EARSHOT)) {
                end(who);
                return;
            }
            if (now - session.lastActivity > IDLE_TIMEOUT_MS) {
                sessions.remove(id);
                Player p = plugin.getServer().getPlayer(id);
                if (p != null) {
                    p.sendRichMessage("<gray><i>The conversation fades.");
                }
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    private static boolean isFarewell(String message) {
        String m = message.toLowerCase(java.util.Locale.ROOT).replaceAll("[\\p{Punct}]+$", "").trim();
        return m.equals("bye") || m.equals("goodbye") || m.equals("farewell") || m.equals("cya")
                || m.equals("see you") || m.equals("see ya") || m.equals("later") || m.equals("leave");
    }

    /**
     * {@code sendRichMessage} parses MiniMessage, where {@code <...>} is a tag. NPC text is untrusted
     * (it comes from a model), so replace the angle brackets with look-alike full-width characters —
     * the reply reads the same but can't inject colors or formatting.
     */
    private static String sanitize(String text) {
        return text.replace('<', '＜').replace('>', '＞');
    }
}
