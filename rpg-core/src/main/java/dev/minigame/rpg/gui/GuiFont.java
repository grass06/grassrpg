package dev.minigame.rpg.gui;

import dev.minigame.rpg.job.Jobs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Map;

/**
 * Builds inventory titles that draw a custom background from the resource pack. Each background is cut
 * into four glyphs of the {@code grassrpg:gui} font, which also has the shifts that put them in place.
 * Both come from {@code tools/gen_gui.py} and must match it.
 */
public final class GuiFont {

    private static final Key GUI_FONT = Key.key("grassrpg", "gui");
    private static final Key PLAIN_FONT = Key.key("minecraft", "default");

    /** Panels in the order they're drawn in the font, four glyphs each. */
    private enum Panel { BAKERY, KITCHEN, FORGE, SHOP, GENERIC }

    private static final char FIRST_GLYPH = 0xE000;
    private static final char TO_LEFT_EDGE = 0xE100;
    private static final char CLOSE_GAP = 0xE101;
    private static final char TO_LOWER_HALF = 0xE102;
    private static final char TO_TITLE = 0xE103;
    private static final char SPACE_1 = 0xE104;
    private static final char SPACE_8 = 0xE105;
    /** Where the middle of the window is, seen from where titles start. */
    private static final int MIDDLE = 80;
    private static final Map<Character, Integer> NARROW = Map.of('i', 2, 'l', 3, 't', 4, '\'', 2, ' ', 4, 'k', 5, 'f', 5, 'I', 4);

    private GuiFont() {
    }

    /** True for players on phones and consoles: Geyser gives them these ids, and can't show the pack's font. */
    public static boolean plain(java.util.UUID player) {
        return player.getMostSignificantBits() == 0;
    }

    /** Title for a production job's crafting screen, chosen by the trained skill. */
    public static Component craftingTitle(String skillId) {
        if (Jobs.BAKER.skillId().equals(skillId)) {
            return panel(Panel.BAKERY);
        } else if (Jobs.COOK.skillId().equals(skillId)) {
            return panel(Panel.KITCHEN);
        } else if (Jobs.BLACKSMITH.skillId().equals(skillId)) {
            return panel(Panel.FORGE);
        }
        // This one has an empty scroll to write on.
        String label = Jobs.CARPENTER.skillId().equals(skillId) ? "Carpentry"
                : Jobs.TAILOR.skillId().equals(skillId) ? "Tailor's Bench" : "Workshop";
        return scrollTitle(label);
    }

    /** Title for any other small screen, written on a scroll. */
    public static Component scrollTitle(String label) {
        return panel(Panel.GENERIC)
                .append(Component.text(space(MIDDLE - width(label) / 2)).font(GUI_FONT))
                .append(Component.text(label, NamedTextColor.DARK_GRAY).font(PLAIN_FONT));
    }

    /** Title for the market/shop screen. */
    public static Component shopTitle() {
        return panel(Panel.SHOP);
    }

    private static Component panel(Panel panel) {
        char first = (char) (FIRST_GLYPH + 4 * panel.ordinal());
        String glyphs = "" + TO_LEFT_EDGE + first + CLOSE_GAP + (char) (first + 1) + TO_LOWER_HALF
                + (char) (first + 2) + CLOSE_GAP + (char) (first + 3) + TO_TITLE;
        // White, because a glyph is tinted by its colour and titles are dark grey by default.
        return Component.empty().append(Component.text(glyphs, NamedTextColor.WHITE).font(GUI_FONT));
    }

    static String space(int pixels) {
        return String.valueOf(SPACE_8).repeat(pixels / 8) + String.valueOf(SPACE_1).repeat(pixels % 8);
    }

    static int width(String text) {
        return text.chars().map(c -> NARROW.getOrDefault((char) c, 6)).sum();
    }
}
