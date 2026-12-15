package dev.minigame.rpg.quest;

import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.Scaling;
import dev.minigame.rpg.quest.Quest.Type;

import java.util.List;
import java.util.Random;

/** Makes up work that suits whoever is asking. */
public final class QuestBoard {

    /** Bosses are only suggested to fighters of at least this level. */
    static final int BOSS_LEVEL = 10;
    private static final List<String> EASY = List.of("zombie", "skeleton", "spider", "creeper");
    private static final List<String> HARD = List.of("bandit", "dire_wolf", "skeleton", "creeper");
    private static final List<MonsterKind> BOSSES = List.of(MonsterKind.BANDIT_KING, MonsterKind.GREYMAW, MonsterKind.COLOSSUS);

    private QuestBoard() {
    }

    /**
     * @param seed        the same person offers the same work until their seed changes
     * @param playerLevel the asker's best combat level
     */
    public static Quest offer(long seed, int playerLevel, String giver) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L);
        r.nextInt();
        int roll = r.nextInt(100);
        int level = Scaling.clamp(playerLevel);
        if (roll >= 80 && playerLevel >= BOSS_LEVEL) {
            return new Quest(Type.BOSS, BOSSES.get(r.nextInt(BOSSES.size())).id(), 1, 0, level,
                    400 + 30L * level, 300 + 60L * level, giver);
        }
        if (roll >= 50 && playerLevel >= 3) {
            return new Quest(Type.LAIR, r.nextInt(3) == 0 ? "wolf_den" : "bandit_camp", 1, 0, level,
                    80 + 12L * level, 100 + 30L * level, giver);
        }
        List<String> prey = playerLevel < 5 ? EASY : HARD;
        int count = 5 + r.nextInt(6);
        return new Quest(Type.HUNT, prey.get(r.nextInt(prey.size())), count, 0, level,
                count * Scaling.coins(level, 1) * 2, count * Scaling.xp(level, 1) / 2, giver);
    }
}
