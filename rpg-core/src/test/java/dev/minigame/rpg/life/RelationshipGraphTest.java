package dev.minigame.rpg.life;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RelationshipGraphTest {

    private final UUID dad = UUID.randomUUID();
    private final UUID mum = UUID.randomUUID();
    private final UUID kid = UUID.randomUUID();
    private final UUID rival = UUID.randomUUID();

    @Test
    void spouseIsSymmetric() {
        RelationshipGraph g = new RelationshipGraph();
        g.link(dad, mum, RelationType.SPOUSE);
        assertEquals(mum, g.spouseOf(dad).orElseThrow());
        assertEquals(dad, g.spouseOf(mum).orElseThrow());
    }

    @Test
    void parentAndChildAreInverse() {
        RelationshipGraph g = new RelationshipGraph();
        g.link(kid, dad, RelationType.PARENT); // dad is kid's parent
        assertEquals(RelationType.PARENT, g.relation(kid, dad).orElseThrow());
        assertEquals(RelationType.CHILD, g.relation(dad, kid).orElseThrow());
        assertTrue(g.childrenOf(dad).contains(kid));
        assertTrue(g.parentsOf(kid).contains(dad));
    }

    @Test
    void rivalsAndFriendsAreSymmetric() {
        RelationshipGraph g = new RelationshipGraph();
        g.link(dad, rival, RelationType.RIVAL);
        assertTrue(g.rivalsOf(dad).contains(rival));
        assertTrue(g.rivalsOf(rival).contains(dad));
    }

    @Test
    void relinkingOverwritesTheRelation() {
        RelationshipGraph g = new RelationshipGraph();
        g.link(dad, rival, RelationType.RIVAL);
        g.link(dad, rival, RelationType.FRIEND); // they made up
        assertEquals(RelationType.FRIEND, g.relation(dad, rival).orElseThrow());
        assertTrue(g.rivalsOf(dad).isEmpty());
    }

    @Test
    void anNpcCannotRelateToItself() {
        RelationshipGraph g = new RelationshipGraph();
        assertThrows(IllegalArgumentException.class, () -> g.link(dad, dad, RelationType.FRIEND));
    }

    @Test
    void unrelatedNpcsHaveNoRelation() {
        RelationshipGraph g = new RelationshipGraph();
        assertTrue(g.relation(dad, kid).isEmpty());
    }
}
