package dev.minigame.rpg.npc;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NpcLookTest {

    @Test
    void roleAliasesMapToTheirOutfit() {
        assertEquals(NpcLook.Outfit.BAKER, NpcLook.outfitFor("Baker"));
        assertEquals(NpcLook.Outfit.COOK, NpcLook.outfitFor("chef"));
        assertEquals(NpcLook.Outfit.BLACKSMITH, NpcLook.outfitFor("smith"));
        assertEquals(NpcLook.Outfit.MERCHANT, NpcLook.outfitFor("shopkeeper"));
        assertEquals(NpcLook.Outfit.GUARD, NpcLook.outfitFor("soldier"));
        assertEquals(NpcLook.Outfit.KING, NpcLook.outfitFor("queen"));
        assertEquals(NpcLook.Outfit.CARPENTER, NpcLook.outfitFor("carpenter"));
        assertEquals(NpcLook.Outfit.TAILOR, NpcLook.outfitFor("tailor"));
        assertEquals(NpcLook.Outfit.VILLAGER, NpcLook.outfitFor("fisherman"));
        assertEquals(NpcLook.Outfit.VILLAGER, NpcLook.outfitFor(null));
    }

    @Test
    void sameNameAndRoleAlwaysLookTheSame() {
        assertEquals(NpcLook.of("baker", "Bob"), NpcLook.of("baker", "Bob"));
    }

    @Test
    void skinKeysPointIntoThePacksNpcFolder() {
        NpcLook look = NpcLook.of("baker", "Bob");
        assertTrue(look.skin().matches("grassrpg:entity/npc/baker_[0-2]"), look.skin());
        assertFalse(look.slim());
    }

    @Test
    void namesSpreadAcrossSkinTones() {
        Set<String> skins = new HashSet<>();
        for (String name : new String[] {"Bob", "Ada", "Tom", "Mira", "Jon", "Edda", "Pell", "Rook", "Sana", "Wen"}) {
            skins.add(NpcLook.of("baker", name).skin());
        }
        assertEquals(3, skins.size(), "ten bakers use every skin tone");
    }

    @Test
    void villagersComeAsMenAndWomenWithMatchingArmWidth() {
        boolean sawMan = false;
        boolean sawWoman = false;
        for (String name : new String[] {"Bob", "Ada", "Tom", "Mira", "Jon", "Edda", "Pell", "Rook", "Sana", "Wen"}) {
            NpcLook look = NpcLook.of("villager", name);
            if (look.skin().contains("villager_woman")) {
                sawWoman = true;
                assertTrue(look.slim(), "women use the slim arm model");
            } else {
                assertTrue(look.skin().contains("villager_man"), look.skin());
                sawMan = true;
                assertFalse(look.slim());
            }
        }
        assertTrue(sawMan && sawWoman);
    }

    @Test
    void workersHoldTheirTools() {
        assertEquals("BREAD", NpcLook.of("baker", "Bob").mainHand());
        assertEquals("MACE", NpcLook.of("blacksmith", "Bob").mainHand());
        assertEquals("IRON_SWORD", NpcLook.of("guard", "Bob").mainHand());
        assertEquals("SHIELD", NpcLook.of("guard", "Bob").offHand());
        assertNull(NpcLook.of("villager", "Bob").mainHand());
    }

    @Test
    void everyOutfitSkinFileIsListed() {
        Set<String> files = new HashSet<>(NpcLook.allSkinFiles());
        for (NpcLook.Outfit outfit : NpcLook.Outfit.values()) {
            for (String name : new String[] {"Bob", "Ada", "Tom", "Mira", "Jon", "Edda"}) {
                String skin = NpcLook.of(outfit.name(), name).skin();
                assertTrue(files.contains(skin.substring(skin.indexOf(':') + 1)), skin);
            }
        }
        assertEquals(NpcLook.TONES * (NpcLook.Outfit.values().length + 1), files.size());
    }
}
