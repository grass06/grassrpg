package dev.minigame.rpg.quest;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.MonsterKind;
import dev.minigame.rpg.monster.Scaling;
import dev.minigame.rpg.quest.Quest.Type;

import java.util.ArrayList;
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
        return offer(seed, playerLevel, giver, List.of(), List.of());
    }

    /**
     * @param prey  what can be hunted around here that isn't found everywhere
     * @param lairs the buildings around here that want clearing out
     */
    public static Quest offer(long seed, int playerLevel, String giver, List<String> prey, List<LairKind> lairs) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L);
        r.nextInt();
        int roll = r.nextInt(100);
        int level = Scaling.clamp(playerLevel);
        if (roll >= 80 && playerLevel >= BOSS_LEVEL) {
            List<MonsterKind> bosses = new ArrayList<>(BOSSES);
            lairs.forEach(k -> k.boss().ifPresent(bosses::add));
            return new Quest(Type.BOSS, bosses.get(r.nextInt(bosses.size())).id(), 1, 0, level,
                    400 + 30L * level, 300 + 60L * level, giver);
        }
        if (roll >= 50 && playerLevel >= 3) {
            List<LairKind> near = lairs.stream().filter(k -> k.boss().isEmpty()).toList();
            String where = !near.isEmpty() && r.nextBoolean() ? near.get(r.nextInt(near.size())).id() : r.nextInt(3) == 0 ? "wolf_den" : "bandit_camp";
            return new Quest(Type.LAIR, where, 1, 0, level,
                    80 + 12L * level, 100 + 30L * level, giver);
        }
        List<String> game = playerLevel < 5 ? EASY : !prey.isEmpty() && r.nextBoolean() ? prey : HARD;
        int count = 5 + r.nextInt(6);
        return new Quest(Type.HUNT, game.get(r.nextInt(game.size())), count, 0, level,
                count * Scaling.coins(level, 1) * 2, count * Scaling.xp(level, 1) / 2, giver);
    }
}
