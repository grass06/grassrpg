package dev.minigame.rpg.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * Guards GrassRPG GUIs: any click or drag in an {@link RpgMenu} inventory is cancelled (so items can't
 * be moved or stolen), and clicks on the menu itself are forwarded to it with their click type. A
 * single listener covers every GrassRPG screen by matching on the inventory holder type.
 */
public final class GuiListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RpgMenu menu)) {
            return;
        }
        event.setCancelled(true); // menus are read-only; actions happen through handleClick
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return; // clicked their own inventory; nothing to do but the cancel above
        }
        menu.handleClick(event.getRawSlot(), event.getClick(), player);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof RpgMenu) {
            event.setCancelled(true);
        }
    }
}
