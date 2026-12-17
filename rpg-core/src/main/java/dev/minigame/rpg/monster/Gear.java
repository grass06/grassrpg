package dev.minigame.rpg.monster;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/** Items monsters leave behind. */
public final class Gear {

    private Gear() {
    }

    static ItemStack item(Loot.Drop d) {
        return new ItemStack(Material.valueOf(d.item()), d.count());
    }

    /** The treasure only this boss has. */
    public static ItemStack trophy(MonsterKind boss) {
        return switch (boss) {
            case BANDIT_KING -> named(Material.DIAMOND_SWORD, "Kingmaker", "Taken from Gorrak, who took it from a king.",
                    Map.of(Enchantment.SHARPNESS, 5, Enchantment.LOOTING, 3, Enchantment.UNBREAKING, 3));
            case GREYMAW -> named(Material.BOW, "Wolfsong", "Its string hums like a distant howl.",
                    Map.of(Enchantment.POWER, 5, Enchantment.PUNCH, 1, Enchantment.UNBREAKING, 3));
            case COLOSSUS -> named(Material.DIAMOND_CHESTPLATE, "Heart of the Colossus", "Still warm, and heavier than it looks.",
                    Map.of(Enchantment.PROTECTION, 4, Enchantment.THORNS, 2, Enchantment.UNBREAKING, 3));
            case ELF_QUEEN -> named(Material.CROSSBOW, "Moonpiercer", "Three bolts at once, and none of them make a sound.",
                    Map.of(Enchantment.MULTISHOT, 1, Enchantment.QUICK_CHARGE, 3, Enchantment.UNBREAKING, 3));
            case PHARAOH -> named(Material.DIAMOND_HELMET, "Crown of the Sunless King", "He wore it for three thousand years in the dark.",
                    Map.of(Enchantment.PROTECTION, 4, Enchantment.RESPIRATION, 3, Enchantment.UNBREAKING, 3));
            case EMBER_LORD -> named(Material.DIAMOND_AXE, "Cinderfall", "The edge never quite stops glowing.",
                    Map.of(Enchantment.SHARPNESS, 5, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3));
            case CAPTAIN -> named(Material.IRON_AXE, "Gatebreaker", "It opened the city from the inside.",
                    Map.of(Enchantment.SHARPNESS, 4, Enchantment.EFFICIENCY, 4, Enchantment.UNBREAKING, 3));
            case CROWNED_HEAD -> named(Material.DIAMOND_SWORD, "Oathbreaker", "A whole kingdom once knelt to it.",
                    Map.of(Enchantment.SHARPNESS, 5, Enchantment.SWEEPING_EDGE, 3, Enchantment.UNBREAKING, 3));
            default -> throw new IllegalArgumentException(boss + " has no treasure");
        };
    }

    private static ItemStack named(Material what, String name, String story, Map<Enchantment, Integer> enchantments) {
        ItemStack item = new ItemStack(what);
        item.editMeta(m -> {
            m.displayName(Component.text(name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            m.lore(List.of(Component.text(story, NamedTextColor.GRAY)));
            enchantments.forEach((e, level) -> m.addEnchant(e, level, true));
        });
        return item;
    }
}
