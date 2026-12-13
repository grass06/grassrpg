package dev.minigame.rpg.skill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkillSetTest {

    private final XpCurve curve = new StandardXpCurve();

    @Test
    void unknownSkillStartsAtZero() {
        SkillSet skills = new SkillSet();
        assertEquals(SkillProgress.START, skills.get("baking"));
        assertEquals(1, skills.get("baking").level(curve));
    }

    @Test
    void addingXpAccumulates() {
        SkillSet skills = new SkillSet();
        skills.addXp("baking", 30, curve);
        skills.addXp("baking", 15, curve);
        assertEquals(45L, skills.get("baking").totalXp());
    }

    @Test
    void addXpReportsLevelUps() {
        SkillSet skills = new SkillSet();
        long toLevel2 = curve.totalXpForLevel(2);

        LevelUp first = skills.addXp("baking", toLevel2 - 1, curve);
        assertFalse(first.leveledUp());
        assertEquals(1, first.toLevel());

        LevelUp second = skills.addXp("baking", 1, curve);
        assertTrue(second.leveledUp());
        assertEquals(1, second.fromLevel());
        assertEquals(2, second.toLevel());
    }

    @Test
    void skillsAreIndependent() {
        SkillSet skills = new SkillSet();
        skills.addXp("baking", curve.totalXpForLevel(3), curve);
        assertEquals(3, skills.get("baking").level(curve));
        assertEquals(1, skills.get("mining").level(curve));
    }

    @Test
    void progressWithinALevelIsReported() {
        long toLevel2 = curve.totalXpForLevel(2);
        SkillProgress p = SkillProgress.START.addXp(toLevel2 + 5);
        assertEquals(2, p.level(curve));
        assertEquals(5L, p.xpIntoLevel(curve));
        assertEquals(curve.totalXpForLevel(3) - curve.totalXpForLevel(2), p.xpForNextLevel(curve));
    }

    @Test
    void negativeXpIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> SkillProgress.START.addXp(-1));
        assertThrows(IllegalArgumentException.class, () -> new SkillSet().addXp("baking", -5, curve));
    }
}
