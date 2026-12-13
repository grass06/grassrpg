package dev.minigame.rpg.life;

import dev.minigame.rpg.dialogue.NpcPersona;
import dev.minigame.rpg.reputation.DignityTier;
import dev.minigame.rpg.reputation.ReputationTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PersonaFactoryTest {

    @Test
    void weavesFamilyRoutineAndPlayerStandingIntoTheContext() {
        Village v = new Village();
        NpcIdentity mabel = new NpcIdentity(java.util.UUID.randomUUID(), "Mabel", "village baker", 40);
        v.add(mabel, "warm and chatty", Routines.villager("her cottage", "the bakery"));
        v.generateFamily(mabel, "Tom", "Pip", "her cottage");

        NpcPersona persona = PersonaFactory.build(mabel, v.personality(mabel.id()), v.graph(),
                v.directory(), v.routine(mabel.id()), 9, ReputationTier.LIKED, DignityTier.HONORED);

        assertEquals("Mabel", persona.name());
        assertEquals("village baker", persona.role());
        String ctx = persona.context();
        assertTrue(ctx.contains("Tom"), "spouse named");
        assertTrue(ctx.contains("Pip"), "child named");
        assertTrue(ctx.contains("hard at work"), "9am routine is work");
        assertTrue(ctx.contains("the bakery"));
        assertTrue(ctx.contains("well liked"), "player reputation");
        assertTrue(ctx.contains("honorably"), "player dignity");
    }

    @Test
    void omitsContextThatIsNotSupplied() {
        NpcIdentity hermit = new NpcIdentity(java.util.UUID.randomUUID(), "Rowan", "hermit", 60);
        NpcPersona persona = PersonaFactory.build(hermit, "gruff", null, null, null, null, null, null);
        assertEquals("Rowan", persona.name());
        assertTrue(persona.context().contains("60 years old"));
        assertFalse(persona.context().contains("spouse"));
        assertFalse(persona.context().contains("traveller"));
    }

    @Test
    void nightRoutineReadsAsResting() {
        Village v = new Village();
        NpcIdentity mabel = new NpcIdentity(java.util.UUID.randomUUID(), "Mabel", "baker", 40);
        v.add(mabel, "warm", Routines.villager("home", "bakery"));
        NpcPersona persona = PersonaFactory.build(mabel, "warm", v.graph(), v.directory(),
                v.routine(mabel.id()), 2, ReputationTier.NEUTRAL, DignityTier.COMMON);
        assertTrue(persona.context().contains("trying to rest"));
        assertTrue(persona.context().contains("unknown to you"), "neutral standing");
    }
}
