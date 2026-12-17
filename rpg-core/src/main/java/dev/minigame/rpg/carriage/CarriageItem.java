package dev.minigame.rpg.carriage;

import dev.minigame.rpg.npc.Mannequins;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** A carriage packed up to carry around. */
public final class CarriageItem {

    private CarriageItem() {
    }

    public static ItemStack of(CarriageKind kind) {
        ItemStack stack = Mannequins.model("grassrpg:carriage/" + kind.model());
        stack.editMeta(meta -> {
            meta.displayName(line(kind.displayName(), NamedTextColor.GOLD));
            meta.setMaxStackSize(1);
            meta.lore(about(kind));
            meta.getPersistentDataContainer().set(Carriage.KIND, PersistentDataType.STRING, kind.name());
        });
        return stack;
    }

    public static List<Component> about(CarriageKind kind) {
        int horses = kind.team().size();
        return List.of(
                line(horses + (horses == 1 ? " horse, " : " horses, ") + kind.seats().size() + " seats, "
                        + kind.cargoRows() * 9 + " slots in the trunk", NamedTextColor.GRAY),
                line("Right-click the ground to put it down.", NamedTextColor.DARK_GRAY));
    }

    /** The kind in this item, or null if it isn't one. */
    public static CarriageKind in(ItemStack stack) {
        String kind = stack == null || stack.isEmpty() ? null : stack.getPersistentDataContainer().get(Carriage.KIND, PersistentDataType.STRING);
        try {
            return kind == null ? null : CarriageKind.valueOf(kind);
        } catch (IllegalArgumentException gone) {
            return null;
        }
    }

    public static Component line(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }
}
