package dev.minigame.rpg.season;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** The things a festival hands out: its tokens, and the hat they buy. Neither can be placed, crafted or sold. */
public final class FestivalItems {

    /** Set on every festival item: the season's id for tokens, "hat" on hats. */
    public static final NamespacedKey KEY = new NamespacedKey("grassrpg", "festival");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);

    private FestivalItems() {
    }

    public static ItemStack tokens(Season.Time time, int amount) {
        Season s = time.season();
        ItemStack item = new ItemStack(Material.valueOf(s.tokenItem()), amount);
        item.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        item.editMeta(m -> {
            m.displayName(plain(s.symbol() + " " + s.token(), NamedTextColor.AQUA));
            m.lore(List.of(plain("A token of the " + s.festival() + " festival.", NamedTextColor.GRAY),
                    plain("Spend it with /event before " + DAY.format(time.end()) + ".", NamedTextColor.DARK_GRAY)));
            m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, time.id());
        });
        return item;
    }

    public static ItemStack hat(Season.Time time) {
        Season s = time.season();
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key("grassrpg:hat/" + s.hat()));
        item.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD).build());
        item.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        item.editMeta(m -> {
            m.displayName(plain(s.hatName(), NamedTextColor.GOLD));
            m.lore(List.of(plain("Earned in the " + s.festival() + " of " + time.start().getYear() + ".", NamedTextColor.GRAY),
                    plain("Wear it on your head.", NamedTextColor.DARK_GRAY)));
            m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, "hat");
        });
        return item;
    }

    /** True for anything a festival handed out. */
    public static boolean festive(ItemStack item) {
        return item != null && !item.isEmpty() && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(KEY);
    }

    /** True for a token of this season. */
    public static boolean token(ItemStack item, Season.Time time) {
        return festive(item) && time.id().equals(item.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING));
    }

    /** How many of this season's tokens are in the inventory. */
    public static int count(PlayerInventory inv, Season.Time time) {
        int n = 0;
        for (ItemStack i : inv.getStorageContents()) {
            if (token(i, time)) {
                n += i.getAmount();
            }
        }
        return n;
    }

    /** Takes {@code amount} of this season's tokens, if they're all there; returns whether it did. */
    public static boolean take(PlayerInventory inv, Season.Time time, int amount) {
        if (count(inv, time) < amount) {
            return false;
        }
        ItemStack[] all = inv.getStorageContents();
        int left = amount;
        for (int i = 0; i < all.length && left > 0; i++) {
            if (token(all[i], time)) {
                int used = Math.min(left, all[i].getAmount());
                left -= used;
                all[i].setAmount(all[i].getAmount() - used);
            }
        }
        inv.setStorageContents(all);
        return true;
    }

    private static Component plain(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }
}
