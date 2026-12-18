package dev.minigame.rpg.plugin;

import dev.minigame.rpg.gui.RpgMenu;
import dev.minigame.rpg.shop.ShopOffer;
import dev.minigame.rpg.visual.PackTextures;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * The counter of a player's shop: what it deals in, at what price, and how many it has or still wants.
 * At a selling shop a click buys one lot (shift: a stackful); at a buying shop a click sells one lot
 * (shift: all you carry), as does clicking the thing in your own pack.
 */
final class PlayerShopMenu implements RpgMenu {

    private static final int ITEM_SLOT = 13;
    private static final int PURSE_SLOT = 22;
    private static final int TILL_SLOT = 18;

    private final PlayerShops shops;
    private final PlayerShops.Shop shop;
    private final Player viewer;
    private final Inventory inventory;

    PlayerShopMenu(PlayerShops shops, PlayerShops.Shop shop, Player viewer) {
        this.shops = shops;
        this.shop = shop;
        this.viewer = viewer;
        this.inventory = Bukkit.createInventory(this, 27, Component.text(shops.ownerName(shop) + "'s shop"));
    }

    void open() {
        populate();
        viewer.openInventory(inventory);
    }

    private int bulk() {
        return Math.max(1, shop.kind.getMaxStackSize() / shop.offer.lot());
    }

    private void populate() {
        inventory.clear();
        int lot = shop.offer.lot();
        ItemStack icon = shop.kind.asQuantity(Math.min(lot, shop.kind.getMaxStackSize()));
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = new ArrayList<>(meta.hasLore() && meta.lore() != null ? meta.lore() : List.of());
        lore.add(Component.empty());
        lore.add(line((shop.selling() ? "Price: " : "Pays: ") + shop.offer.priceText(), NamedTextColor.YELLOW));
        Inventory chest = shops.inventory(shop);
        boolean own = viewer.getUniqueId().equals(shop.owner);
        if (shop.selling()) {
            lore.add(line("In stock: " + shop.stock, shop.stock >= lot ? NamedTextColor.GREEN : NamedTextColor.RED));
            if (!own) {
                lore.add(Component.empty());
                lore.add(line("Click: buy " + lot, NamedTextColor.GRAY));
                lore.add(line("Shift-click: buy " + bulk() * lot + " (" + shop.offer.cost(bulk()) + ")", NamedTextColor.GRAY));
            }
        } else {
            int room = chest == null ? 0 : PlayerShops.room(chest, shop.kind);
            long paid = shops.till(shop.owner).copper() / shop.offer.price().copper() * lot;
            int wants = (int) Math.min(room, paid);
            lore.add(line(wants >= lot ? "Still buying " + wants : room < lot ? "The chest is full" : "Out of coin",
                    wants >= lot ? NamedTextColor.GREEN : NamedTextColor.RED));
            if (!own) {
                lore.add(line("You have " + PlayerShops.count(viewer.getInventory(), shop.kind), NamedTextColor.GRAY));
                lore.add(Component.empty());
                lore.add(line("Click: sell " + lot, NamedTextColor.GRAY));
                lore.add(line("Shift-click: sell all you have", NamedTextColor.GRAY));
                lore.add(line("A " + ShopOffer.FEE_PERCENT + "% market fee comes off.", NamedTextColor.DARK_GRAY));
            }
        }
        lore.add(line(shop.selling() ? "Sold by " + shops.ownerName(shop) : "Bought by " + shops.ownerName(shop),
                NamedTextColor.DARK_GRAY));
        meta.lore(lore);
        icon.setItemMeta(meta);
        inventory.setItem(ITEM_SLOT, icon);

        ItemStack purse = PackTextures.paper(PackTextures.PURSE);
        ItemMeta pm = purse.getItemMeta();
        pm.displayName(line("Purse: " + shops.profile(viewer).purse().balance(), NamedTextColor.GOLD));
        purse.setItemMeta(pm);
        inventory.setItem(PURSE_SLOT, purse);

        if (own) {
            ItemStack till = new ItemStack(org.bukkit.Material.GOLD_NUGGET);
            ItemMeta tm = till.getItemMeta();
            tm.displayName(line("Your till: " + shops.till(shop.owner), NamedTextColor.GOLD));
            tm.lore(List.of(line("This is your shop, as others see it.", NamedTextColor.GRAY),
                    line("/shop collect - takings to your purse", NamedTextColor.GRAY),
                    line("/shop fund <amount> - coins for buying", NamedTextColor.GRAY),
                    line("Break the sign to close the shop.", NamedTextColor.GRAY)));
            till.setItemMeta(tm);
            inventory.setItem(TILL_SLOT, till);
        }
    }

    @Override
    public void handleClick(int rawSlot, ClickType click, Player player) {
        if (rawSlot != ITEM_SLOT) {
            return;
        }
        boolean all = click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT;
        if (!all && click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        trade(player, all);
    }

    @Override
    public void handleOwnInventoryClick(int slot, ClickType click, Player player) {
        ItemStack item = player.getInventory().getItem(slot);
        if (shop.selling() || item == null || !item.isSimilar(shop.kind)) {
            return;
        }
        trade(player, click.isShiftClick());
    }

    private void trade(Player player, boolean all) {
        if (shop.selling()) {
            shops.buy(player, shop, all ? bulk() : 1);
        } else {
            shops.sell(player, shop, all ? Integer.MAX_VALUE : 1);
        }
        if (player.getOpenInventory().getTopInventory().getHolder() == this) {
            populate();
        }
    }

    private static Component line(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
