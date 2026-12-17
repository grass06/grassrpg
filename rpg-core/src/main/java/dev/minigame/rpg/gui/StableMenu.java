package dev.minigame.rpg.gui;

import dev.minigame.rpg.carriage.CarriageItem;
import dev.minigame.rpg.carriage.CarriageKind;
import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Where merchants sell carriages. */
final class StableMenu implements RpgMenu {

    private static final int[] SLOTS = {12, 14};

    private final PlayerProfile profile;
    private final Inventory inventory;

    StableMenu(PlayerProfile profile) {
        this.profile = profile;
        this.inventory = Bukkit.createInventory(this, 27,
                GuiFont.plain(profile.playerId()) ? Component.text("Carriages") : GuiFont.scrollTitle("Carriages"));
        for (CarriageKind kind : CarriageKind.values()) {
            ItemStack icon = CarriageItem.of(kind);
            List<Component> lore = new ArrayList<>(CarriageItem.about(kind));
            lore.add(Component.empty());
            lore.add(CarriageItem.line("Price: " + kind.price(), NamedTextColor.YELLOW));
            lore.add(CarriageItem.line("Click to buy", NamedTextColor.DARK_GRAY));
            icon.editMeta(m -> m.lore(lore));
            inventory.setItem(SLOTS[kind.ordinal()], icon);
        }
    }

    @Override
    public void handleClick(int rawSlot, ClickType click, Player player) {
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        for (CarriageKind kind : CarriageKind.values()) {
            if (rawSlot == SLOTS[kind.ordinal()]) {
                buy(kind, player);
            }
        }
    }

    private void buy(CarriageKind kind, Player player) {
        String name = kind.displayName().toLowerCase(Locale.ROOT);
        try {
            profile.purse().withdraw(kind.price());
        } catch (InsufficientFundsException e) {
            player.sendRichMessage("<red>A " + name + " costs <yellow>" + kind.price() + "<red>, and you have <yellow>"
                    + profile.purse().balance() + "<red>.");
            return;
        }
        // Closed at once, so that a hasty double click doesn't buy two.
        player.closeInventory();
        player.getInventory().addItem(CarriageItem.of(kind)).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.playSound(player, Sound.ENTITY_HORSE_AMBIENT, 1, 1);
        player.sendRichMessage("<green>Bought a <white>" + name + "<green> for <yellow>" + kind.price()
                + "<green>. <gray>Right-click open ground to put it down.");
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
