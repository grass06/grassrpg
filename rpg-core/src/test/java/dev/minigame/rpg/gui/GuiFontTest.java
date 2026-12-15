package dev.minigame.rpg.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GuiFontTest {

    /** Every character a title draws with has to be in the pack's font, or players see boxes. */
    @Test
    void thePackHasEveryGlyph() throws Exception {
        String font = Files.readString(Path.of("..", "resourcepack", "assets", "grassrpg", "font", "gui.json"));
        for (Component title : new Component[] {GuiFont.shopTitle(), GuiFont.craftingTitle("baking"), GuiFont.craftingTitle("cooking"),
                GuiFont.craftingTitle("smithing"), GuiFont.craftingTitle("tailoring")}) {
            TextComponent glyphs = (TextComponent) title.children().getFirst();
            assertEquals(NamedTextColor.WHITE, glyphs.color());
            glyphs.content().chars().forEach(c ->
                    assertTrue(font.contains(String.format("\\u%04x", c)), () -> Integer.toHexString(c) + " is missing"));
        }
    }

    @Test
    void spacesAddUp() {
        assertEquals(3 + 5, GuiFont.space(29).length());
        assertEquals(52, GuiFont.width("Carpentry"));
    }
}
