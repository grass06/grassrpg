package dev.minigame.rpg.gui;

import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

import java.util.Random;

/**
 * Guards GrassRPG GUIs: any click or drag in one of our {@link InventoryHolder} inventories is
 * cancelled (so items can't be moved or stolen), and clicks on a recipe slot are routed to the menu.
 * A single listener covers every GrassRPG screen by matching on the inventory holder type.
 */
public final class GuiListener implements Listener {

    private final ProfileService profiles;
    private final XpCurve curve;
    private final Random rng = new Random();

    public GuiListener(ProfileService profiles, XpCurve curve) {
        this.profiles = profiles;
        this.curve = curve;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CraftingMenu menu)) {
            return;
        }
        event.setCancelled(true); // our GUI is read-only except for the handled recipe slots
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return; // clicked their own inventory; nothing to do but the cancel above
        }
        PlayerProfile profile = profiles.get(player.getUniqueId()).orElse(null);
        if (profile != null) {
            menu.handleClick(event.getRawSlot(), player, rng);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof CraftingMenu) {
            event.setCancelled(true);
        }
    }
}
