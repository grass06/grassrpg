package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

/**
 * What war does to the cities of kingdoms that were always there, so that their people can put it right
 * in peacetime: how every block was before somebody broke it, burnt it or put something in its place.
 */
final class Scars implements Listener {

    /** How often {@link #mend} should run. */
    static final int PERIOD = 40;
    /** Nothing is put back with a player this near, so nobody gets walled in or sees it happen. */
    private static final int OUT_OF_SIGHT = 40;
    private static final int CHUNKS_PER_RUN = 4;
    /** Below this are only caves, where lava and water flow by themselves. */
    private static final int CELLARS = 40;
    private static final BlockFace[] SIDES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private record Spot(int x, int y, int z) {
    }

    private final ClaimMap claims;
    /** Whether a kingdom is at war. */
    private final Predicate<UUID> fighting;
    private final Path file;
    private final Logger log;
    private final Map<ChunkPos, Map<Spot, String>> before = new HashMap<>();
    private boolean changed;

    Scars(ClaimMap claims, Predicate<UUID> fighting, Path file, Logger log) {
        this.claims = claims;
        this.fighting = fighting;
        this.file = file;
        this.log = log;
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                String[] p = line.split("\t", 5);
                if (p.length == 5) {
                    Spot s = new Spot(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                    before.computeIfAbsent(new ChunkPos(p[0], s.x >> 4, s.z >> 4), c -> new HashMap<>()).put(s, p[4]);
                }
            }
        } catch (IOException | RuntimeException e) {
            log.log(Level.WARNING, "Could not read " + file, e);
        }
    }

    void save() {
        if (!changed) {
            return;
        }
        List<String> lines = new ArrayList<>();
        before.forEach((c, spots) -> spots.forEach((s, data) ->
                lines.add(c.world() + "\t" + s.x + "\t" + s.y + "\t" + s.z + "\t" + data)));
        try {
            Files.write(file, lines);
            changed = false;
        } catch (IOException e) {
            log.log(Level.WARNING, "Could not save " + file, e);
        }
    }

    private static ChunkPos chunk(Block b) {
        return new ChunkPos(b.getWorld().getName(), b.getX() >> 4, b.getZ() >> 4);
    }

    private boolean matters(Block b) {
        if (b.getY() < CELLARS) {
            return false;
        }
        Optional<UUID> owner = claims.owner(chunk(b));
        return owner.isPresent() && Kingdom.isNatural(owner.get()) && fighting.test(owner.get());
    }

    private void note(Block b, BlockData was) {
        note(b, was.getAsString());
    }

    private void note(Block b, String was) {
        changed |= before.computeIfAbsent(chunk(b), c -> new HashMap<>())
                .putIfAbsent(new Spot(b.getX(), b.getY(), b.getZ()), was) == null;
    }

    /** A block the way it's written down: its data, and for a sign what each line says. */
    private static String describe(Block b) {
        String data = b.getBlockData().getAsString();
        return !(b.getState(false) instanceof Sign sign) ? data : data + "\t" + sign.getSide(Side.FRONT).lines().stream()
                .map(GsonComponentSerializer.gson()::serialize).collect(Collectors.joining("\t"));
    }

    /** False for what somebody has put there since the war began. */
    private boolean original(Block b) {
        String was = before.getOrDefault(chunk(b), Map.of()).get(new Spot(b.getX(), b.getY(), b.getZ()));
        return was == null || was.split("[\\[\t]", 2)[0].equals(b.getType().getKey().toString());
    }

    // It will all be put back, so nobody gets to keep it as well.

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlunder(BlockBreakEvent e) {
        if (matters(e.getBlock()) && original(e.getBlock())) {
            e.setDropItems(false);
            e.setExpToDrop(0);
            e.getPlayer().sendActionBar(Component.text("It falls to rubble.", NamedTextColor.GRAY));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onShatter(EntityExplodeEvent e) {
        if (e.blockList().stream().anyMatch(this::matters)) {
            e.setYield(0);
        }
    }

    /** Remembers a block and whatever may hang from it, stand on it or be its other half. */
    private void gone(Block b) {
        if (!matters(b)) {
            return;
        }
        note(b, describe(b));
        for (BlockFace f : SIDES) {
            Block next = b.getRelative(f);
            if (!next.isEmpty() && !next.getType().isOccluding() && matters(next)) {
                note(next, describe(next));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        gone(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        BlockState was = e.getBlockReplacedState();
        if (matters(e.getBlock())) {
            note(e.getBlock(), was.getBlockData());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().forEach(this::gone);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlast(BlockExplodeEvent e) {
        e.blockList().forEach(this::gone);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        gone(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent e) {
        gone(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        gone(e.getToBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPour(PlayerBucketEmptyEvent e) {
        gone(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onScoop(PlayerBucketFillEvent e) {
        gone(e.getBlock());
    }

    /** Puts right the loaded land of kingdoms that are at peace again, where nobody is looking. */
    void mend() {
        int done = 0;
        for (Iterator<Map.Entry<ChunkPos, Map<Spot, String>>> i = before.entrySet().iterator(); i.hasNext() && done < CHUNKS_PER_RUN; ) {
            var e = i.next();
            ChunkPos c = e.getKey();
            World world = Bukkit.getWorld(c.world());
            if (world == null || !world.isChunkLoaded(c.x(), c.z()) || claims.owner(c).filter(fighting).isPresent() || watched(world, c)) {
                continue;
            }
            i.remove();
            changed = true;
            done++;
            e.getValue().entrySet().stream().sorted(Comparator.comparingInt(s -> s.getKey().y)).forEach(s -> {
                try {
                    restore(world.getBlockAt(s.getKey().x, s.getKey().y, s.getKey().z), s.getValue());
                } catch (RuntimeException broken) { // a block this version of the game doesn't know, say
                    log.log(Level.WARNING, "Could not put back " + s, broken);
                }
            });
        }
    }

    private static boolean watched(World world, ChunkPos c) {
        for (Player p : world.getPlayers()) {
            if (Math.abs(p.getX() - (c.x() * 16 + 8)) < OUT_OF_SIGHT && Math.abs(p.getZ() - (c.z() * 16 + 8)) < OUT_OF_SIGHT) {
                return true;
            }
        }
        return false;
    }

    private static void restore(Block b, String description) {
        String[] parts = description.split("\t");
        BlockData was = Bukkit.createBlockData(parts[0]);
        if (b.getBlockData().equals(was)) {
            return;
        }
        // Whatever somebody left in a chest there is theirs.
        if (b.getType() != was.getMaterial() && b.getState(false) instanceof Container box) {
            for (ItemStack item : box.getInventory().getContents()) {
                if (item != null && !item.isEmpty()) {
                    b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), item);
                }
            }
            box.getInventory().clear();
        }
        b.setBlockData(was, false);
        if (parts.length > 1 && b.getState() instanceof Sign sign) {
            for (int line = 0; line < parts.length - 1; line++) {
                sign.getSide(Side.FRONT).line(line, GsonComponentSerializer.gson().deserialize(parts[line + 1]));
            }
            sign.update(false, false);
        }
    }
}
