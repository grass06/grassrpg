package dev.minigame.rpg.skill;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A player's collection of skills, keyed by skill id (e.g. "baking", "mining"). Unknown skills read
 * as {@link SkillProgress#START}. Backed by a concurrent map so XP can be awarded from async tasks.
 */
public final class SkillSet {

    private final Map<String, SkillProgress> skills = new ConcurrentHashMap<>();

    public SkillSet() {
    }

    /** Rehydrates a skill set from stored totals (used by persistence). */
    public SkillSet(Map<String, SkillProgress> initial) {
        skills.putAll(initial);
    }

    public SkillProgress get(String skillId) {
        return skills.getOrDefault(skillId, SkillProgress.START);
    }

    /** Awards XP and reports the before/after levels so callers can react to a level-up. */
    public LevelUp addXp(String skillId, long amount, XpCurve curve) {
        SkillProgress before = get(skillId);
        int fromLevel = before.level(curve);
        SkillProgress after = before.addXp(amount);
        skills.put(skillId, after);
        return new LevelUp(skillId, fromLevel, after.level(curve), after);
    }

    /** An immutable view of every skill that has any XP, for persistence or display. */
    public Map<String, SkillProgress> view() {
        return Map.copyOf(skills);
    }
}
