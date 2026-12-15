package dev.minigame.rpg.quest;

import dev.minigame.rpg.quest.Quest.Type;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class QuestTest {

    @Test
    void countsOnlyWhatItIsAbout() {
        Quest q = new Quest(Type.HUNT, "zombie", 2, 0, 3, 50, 60, "Garrick");
        assertTrue(q.after(Type.HUNT, "skeleton").isEmpty());
        assertTrue(q.after(Type.BOSS, "zombie").isEmpty());
        Quest done = q.after(Type.HUNT, "zombie").orElseThrow().after(Type.HUNT, "zombie").orElseThrow();
        assertTrue(done.complete());
        assertTrue(done.after(Type.HUNT, "zombie").isEmpty(), "no counting past the end");
    }

    @Test
    void survivesStorage() {
        Quest q = new Quest(Type.BOSS, "greymaw", 1, 0, 12, 700, 900, "Hilda the Younger");
        assertEquals(Optional.of(q), Quest.parse(q.text()));
        assertEquals("Slay Greymaw, Mother of Wolves", q.task());
        assertTrue(Quest.parse(null).isEmpty());
        assertTrue(Quest.parse("nonsense").isEmpty());
        assertTrue(Quest.parse("HUNT|zombie|x|0|1|1|1|A").isEmpty());
        assertEquals(Optional.of("a b"), Quest.parse(new Quest(Type.HUNT, "zombie", 1, 0, 1, 1, 1, "a|b").text()).map(Quest::giver));
    }

    @Test
    void newcomersOnlyGetEasyHunts() {
        for (int seed = 0; seed < 300; seed++) {
            Quest q = QuestBoard.offer(seed, 1, "A");
            assertEquals(Type.HUNT, q.type());
            assertFalse(q.target().equals("bandit") || q.target().equals("dire_wolf"));
            assertTrue(q.coins() > 0 && q.xp() > 0);
        }
    }

    @Test
    void veteransGetEveryKindAndTheSamePersonSticksToTheirOffer() {
        Set<Type> seen = EnumSet.noneOf(Type.class);
        for (int seed = 0; seed < 300; seed++) {
            seen.add(QuestBoard.offer(seed, 20, "A").type());
            assertEquals(QuestBoard.offer(seed, 20, "A"), QuestBoard.offer(seed, 20, "A"));
        }
        assertEquals(EnumSet.allOf(Type.class), seen);
    }
}
