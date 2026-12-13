package dev.minigame.rpg.gui;

import dev.minigame.rpg.job.Jobs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Builds inventory titles that draw a custom GUI background from the resource pack. Each background
 * is a glyph in the {@code grassrpg:gui} bitmap font (see {@code resourcepack/assets/grassrpg/font/
 * gui.json}); setting the inventory title to that glyph renders the panel behind the slots. A plain
 * label is appended so the screen is still legible even before the font's ascent/height are tuned.
 */
public final class GuiFont {

    private static final Key GUI_FONT = Key.key("grassrpg", "gui");

    private GuiFont() {
    }

    /** Title for a production job's crafting screen, chosen by the trained skill. */
    public static Component craftingTitle(String skillId) {
        char glyph;
        String label;
        if (Jobs.BAKER.skillId().equals(skillId)) {
            glyph = '';
            label = "Bakery";
        } else if (Jobs.COOK.skillId().equals(skillId)) {
            glyph = '';
            label = "Kitchen";
        } else if (Jobs.BLACKSMITH.skillId().equals(skillId)) {
            glyph = '';
            label = "Forge";
        } else if (Jobs.CARPENTER.skillId().equals(skillId)) {
            glyph = '';
            label = "Carpentry";
        } else if (Jobs.TAILOR.skillId().equals(skillId)) {
            glyph = '';
            label = "Tailor's Bench";
        } else {
            glyph = '';
            label = "Workshop";
        }
        return Component.text(String.valueOf(glyph)).font(GUI_FONT)
                .append(Component.text("  " + label).color(NamedTextColor.DARK_GRAY)
                        .font(Key.key("minecraft", "default")));
    }

    /** Title for the market/shop screen. */
    public static Component shopTitle(String shopName) {
        return Component.text("\ue003").font(GUI_FONT)
                .append(Component.text("  " + shopName).color(NamedTextColor.DARK_GRAY)
                        .font(Key.key("minecraft", "default")));
    }
}
