package dev.minigame.rpg.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.InventoryHolder;

/**
 * A GrassRPG inventory screen. {@link GuiListener} recognises any inventory whose holder is an
 * {@code RpgMenu}, cancels all item movement in it, and forwards clicks on the top inventory here.
 */
public interface RpgMenu extends InventoryHolder {

    /** Handle a click on {@code rawSlot} of the menu (top inventory) with the given click type. */
    void handleClick(int rawSlot, ClickType click, Player player);

    /** Handle a click on {@code slot} of the player's own inventory while the menu is open. */
    default void handleOwnInventoryClick(int slot, ClickType click, Player player) {
    }
}
