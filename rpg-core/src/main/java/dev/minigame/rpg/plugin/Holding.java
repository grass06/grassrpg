package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/** Land that's being loaded, made first if need be, and then stays loaded until it's released. Main thread only. */
final class Holding {

    /** Chunks asked for at a time, so that making new land leaves room for the players' own. */
    private static final int AT_ONCE = 24;

    private final Plugin plugin;
    private final World world;
    private final Deque<ChunkPos> waiting;
    private final List<ChunkPos> held = new ArrayList<>();
    private final int size;
    private int asked;
    private boolean released;

    Holding(Plugin plugin, World world, Collection<ChunkPos> chunks) {
        this.plugin = plugin;
        this.world = world;
        this.waiting = new ArrayDeque<>(chunks);
        this.size = chunks.size();
        more();
    }

    private void more() {
        while (!released && asked < AT_ONCE && !waiting.isEmpty()) {
            ChunkPos c = waiting.poll();
            asked++;
            world.getChunkAtAsync(c.x(), c.z(), true).thenAccept(chunk -> {
                asked--;
                if (released) {
                    return;
                }
                world.addPluginChunkTicket(c.x(), c.z(), plugin);
                held.add(c);
                more();
            });
        }
    }

    boolean ready() {
        return held.size() == size;
    }

    void release() {
        released = true;
        held.forEach(c -> world.removePluginChunkTicket(c.x(), c.z(), plugin));
        held.clear();
    }
}
