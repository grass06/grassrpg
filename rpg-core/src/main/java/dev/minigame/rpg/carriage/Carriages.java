package dev.minigame.rpg.carriage;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Every carriage in loaded land, and what players do with them. Also {@code /carriage}. */
public final class Carriages implements Listener, TabExecutor {

    private static final int WAKE = 96;
    private static final int SLEEP = 128;
    /** Where a player's carriages were last seen, one a line: id, kind, world, x, z. */
    private static final NamespacedKey PARKED = new NamespacedKey("grassrpg", "carriages");

    private final Plugin plugin;
    private final Map<UUID, Carriage> carriages = new HashMap<>();
    private int age;

    public Carriages(Plugin plugin) {
        this.plugin = plugin;
        for (World w : plugin.getServer().getWorlds()) {
            adopt(w.getEntities());
        }
    }

    private void adopt(List<Entity> entities) {
        for (Entity e : entities) {
            if (e.getScoreboardTags().contains(Carriage.TAG) && !carriages.containsKey(e.getUniqueId())) {
                Carriage c = Carriage.of(e);
                if (c != null) {
                    carriages.put(c.id(), c);
                }
            }
        }
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        adopt(e.getEntities());
    }

    @EventHandler
    public void onUnload(EntitiesUnloadEvent e) {
        for (Entity x : List.copyOf(e.getEntities())) {
            Carriage c = carriages.remove(x.getUniqueId());
            if (c != null) {
                retire(c);
            }
        }
    }

    private static void retire(Carriage c) {
        c.closeTrunk();
        c.save();
        c.sleep();
    }

    /** Lets everybody off and writes everything down, for when the server stops. */
    public void close() {
        carriages.values().forEach(Carriages::retire);
        carriages.clear();
    }

    /** Runs every tick. */
    public void tick() {
        boolean look = age++ % 20 == 0;
        for (Carriage c : List.copyOf(carriages.values())) {
            if (!c.anchor().isValid()) {
                if (c.anchor().isDead()) { // a command removed it, say
                    c.closeTrunk();
                    c.sleep();
                    carriages.remove(c.id());
                }
                continue;
            }
            if (look) {
                boolean near = seen(c, c.awake() ? SLEEP : WAKE);
                if (c.awake() && (!near || !c.whole())) {
                    c.sleep();
                }
                if (!c.awake() && near && c.canWake()) {
                    c.wake();
                }
                c.closeTrunkFromAfar();
            }
            if (c.awake()) {
                c.tick();
            }
            if (age % 1200 == 0) {
                c.save();
            }
        }
    }

    private static boolean seen(Carriage c, int range) {
        Location at = c.anchor().getLocation();
        for (Player p : at.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(at) < (double) range * range) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPart(Entity e) {
        return e.getScoreboardTags().contains(Carriage.TAG);
    }

    private Carriage whose(Entity e) {
        Carriage c = carriages.get(e.getUniqueId());
        return c != null ? c : carriages.values().stream().filter(x -> x.owns(e)).findFirst().orElse(null);
    }

    private static void hint(Player p, String text, NamedTextColor colour) {
        p.sendActionBar(Component.text(text, colour));
    }

    private static String name(CarriageKind kind) {
        return kind.displayName().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------- clicks

    private final Map<UUID, Long> clickedAt = new java.util.concurrent.ConcurrentHashMap<>();

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (!isPart(e.getRightClicked())) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        Carriage c = whose(e.getRightClicked());
        if (c == null || e.getHand() != EquipmentSlot.HAND || p.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        // One click can come as both kinds of event (the "at" kind reaches this handler too), or as only one.
        long tick = Bukkit.getCurrentTick();
        if (clickedAt.put(p.getUniqueId(), tick) instanceof Long last && last == tick) {
            return;
        }
        boolean aboard = c.carries(p);
        if (aboard || p.isSneaking()) {
            if (c.ownedBy(p)) {
                p.openInventory(c.getInventory());
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.5f, 1.1f);
            } else if (!aboard) {
                hint(p, "The trunk belongs to " + c.ownerName() + ".", NamedTextColor.RED);
            }
            return;
        }
        if (p.isInsideVehicle() || !c.awake()) {
            return;
        }
        int seat = c.board(p);
        if (seat < 0) {
            hint(p, "There's no seat left.", NamedTextColor.RED);
        } else if (seat == 0) {
            hint(p, "W and S to drive, A and D to steer, sprint to gallop, sneak to get off.", NamedTextColor.GOLD);
        } else {
            hint(p, "Sneak to get off.", NamedTextColor.GOLD);
        }
    }

    /** Comes cancelled already for things that can't be hurt. */
    @EventHandler(priority = EventPriority.LOW)
    public void onHit(PrePlayerAttackEntityEvent e) {
        if (!isPart(e.getAttacked())) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        Carriage c = whose(e.getAttacked());
        if (c == null || c.carries(p) || !c.ownedBy(p) && !p.hasPermission("rpg.admin")) {
            return;
        }
        if (!p.isSneaking()) {
            hint(p, "Sneak and hit it to pack it up.", NamedTextColor.GRAY);
        } else if (!c.riders().isEmpty()) {
            hint(p, "There are people in it.", NamedTextColor.RED);
        } else if (!c.empty()) {
            hint(p, "Empty the trunk first (sneak and right-click).", NamedTextColor.RED);
        } else {
            carriages.remove(c.id());
            c.sleep();
            c.anchor().remove();
            p.getInventory().addItem(CarriageItem.of(c.kind())).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_HORSE_SADDLE, 1, 1);
            if (c.ownedBy(p)) {
                remember(p, c.id(), null);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (isPart(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.useItemInHand() == Event.Result.DENY) {
            return;
        }
        CarriageKind kind = CarriageItem.in(e.getItem());
        if (kind == null) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        var block = e.getClickedBlock();
        if (e.getBlockFace() != BlockFace.UP && !block.isPassable()) {
            hint(p, "Put it down on the ground.", NamedTextColor.RED);
            return;
        }
        Location at = block.getLocation().add(0.5, block.isPassable() ? 0 : block.getBoundingBox().getHeight(), 0.5);
        at.setYaw(p.getYaw());
        Carriage c = Carriage.place(kind, p, at);
        if (c == null) {
            hint(p, "No room here. The horses stand ahead of it, the way you're looking.", NamedTextColor.RED);
            return;
        }
        carriages.put(c.id(), c);
        if (c.canWake()) {
            c.wake();
        }
        e.getItem().subtract();
        p.getWorld().playSound(at, Sound.ENTITY_HORSE_AMBIENT, 1, 1);
        p.sendRichMessage("<gold>Your " + name(kind) + " is ready. <gray>Right-click to get on, sneak and right-click "
                + "for the trunk, sneak and hit it to pack it up. <white>/carriage</white> tells where you left it.");
        remember(p, c.id(), c);
    }

    // ------------------------------------------------------------- getting off

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGetOff(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p) || !isPart(e.getDismounted())) {
            return;
        }
        Carriage c = carriages.values().stream().filter(x -> x.isSeat(e.getDismounted())).findFirst().orElse(null);
        if (c == null) {
            return;
        }
        if (c.ownedBy(p)) {
            remember(p, c.id(), c);
        }
        if (!plugin.isEnabled()) {
            return; // the server is stopping, and lets them off itself
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && !p.isDead() && !p.isInsideVehicle() && p.getWorld() == c.anchor().getWorld()
                    && p.getLocation().distanceSquared(c.location()) < 25) {
                p.teleport(c.beside(p));
            }
        });
    }

    /** Whoever leaves the game gets off first, or they'd be saved sitting in mid-air. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        clickedAt.remove(p.getUniqueId());
        carriages.values().stream().filter(c -> c.carries(p)).findFirst().ifPresent(c -> {
            Location at = c.beside(p);
            p.leaveVehicle();
            p.teleport(at);
        });
    }

    @EventHandler
    public void onShut(InventoryCloseEvent e) {
        if (e.getInventory().getHolder(false) instanceof Carriage c) {
            c.save();
        }
    }

    // ------------------------------------------------------------- where did I leave it?

    private static Map<String, String> parked(Player p) {
        Map<String, String> all = new LinkedHashMap<>();
        for (String line : p.getPersistentDataContainer().getOrDefault(PARKED, PersistentDataType.STRING, "").split("\n")) {
            String[] halves = line.split(";", 2);
            if (halves.length == 2) {
                all.put(halves[0], halves[1]);
            }
        }
        return all;
    }

    /** Notes where a carriage is, or with null that it's gone. */
    private static void remember(Player p, UUID id, Carriage c) {
        Map<String, String> all = parked(p);
        if (c == null) {
            all.remove(id.toString());
        } else {
            Location at = c.location();
            all.put(id.toString(), c.kind().name() + ";" + at.getWorld().getName() + ";" + at.getBlockX() + ";" + at.getBlockZ());
        }
        StringBuilder text = new StringBuilder();
        all.forEach((k, v) -> text.append(k).append(';').append(v).append('\n'));
        p.getPersistentDataContainer().set(PARKED, PersistentDataType.STRING, text.toString());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Only players have carriages.");
            return true;
        }
        boolean any = false;
        for (var entry : parked(p).entrySet()) {
            String[] at = entry.getValue().split(";");
            World w = plugin.getServer().getWorld(at[1]);
            int x = Integer.parseInt(at[2]);
            int z = Integer.parseInt(at[3]);
            UUID id = UUID.fromString(entry.getKey());
            Carriage here = carriages.get(id);
            if (here != null) {
                x = here.location().getBlockX();
                z = here.location().getBlockZ();
            } else if (w == null || w.isChunkLoaded(x >> 4, z >> 4) && w.getChunkAt(x >> 4, z >> 4).isEntitiesLoaded()) {
                remember(p, id, null); // it would be here if it still existed
                continue;
            }
            any = true;
            String far = w == p.getWorld() ? ", " + (int) Math.hypot(x - p.getX(), z - p.getZ()) + " blocks away" : " in another world";
            p.sendRichMessage("<gold>Your " + name(CarriageKind.valueOf(at[0])) + "</gold> <gray>stands at <white>x " + x + ", z " + z
                    + "</white>" + far + ".");
        }
        if (!any) {
            p.sendRichMessage("<gray>You have no carriage out. Merchants sell them: open their shop and click the cart at the bottom.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return List.of();
    }
}
