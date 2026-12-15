package dev.minigame.rpg.npc;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.entity.Mannequin;
import org.bukkit.inventory.ItemStack;
import org.bukkit.profile.PlayerTextures;

/** Dressing mannequins from the resource pack. */
public final class Mannequins {

    private Mannequins() {
    }

    /** Puts a pack skin on, with every outer layer showing. */
    public static void skin(Mannequin m, String skin, boolean slim) {
        m.setProfile(ResolvableProfile.resolvableProfile()
                .skinPatch(p -> p.body(Key.key(skin))
                        .model(slim ? PlayerTextures.SkinModel.SLIM : PlayerTextures.SkinModel.CLASSIC))
                .build());
        var parts = m.getSkinParts();
        parts.setHatsEnabled(true);
        parts.setJacketEnabled(true);
        parts.setLeftSleeveEnabled(true);
        parts.setRightSleeveEnabled(true);
        parts.setLeftPantsEnabled(true);
        parts.setRightPantsEnabled(true);
        parts.setCapeEnabled(false);
        m.setSkinParts(parts);
    }

    /** A plain item wearing one of the pack's models, e.g. {@code grassrpg:hat/crown}. */
    public static ItemStack model(String key) {
        return model(Material.PAPER, key);
    }

    public static ItemStack model(Material item, String key) {
        ItemStack stack = new ItemStack(item);
        stack.setData(DataComponentTypes.ITEM_MODEL, Key.key(key));
        return stack;
    }
}
