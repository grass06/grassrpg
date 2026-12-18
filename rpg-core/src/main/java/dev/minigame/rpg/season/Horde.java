package dev.minigame.rpg.season;

import dev.minigame.rpg.monster.MonsterKind;

import java.util.ArrayList;
import java.util.List;

/**
 * How a season's horde comes at a city: three waves, growing with how many stand against it, the last
 * one led by the season's boss.
 */
public final class Horde {

    public static final int WAVES = 3;
    /** Tokens for everyone who fought, when the city holds. */
    public static final int TOKENS = 12;

    private Horde() {
    }

    /** Who comes in {@code wave} (1 to {@link #WAVES}) against this many defenders. */
    public static List<MonsterKind> wave(Season season, int wave, int defenders) {
        int d = Math.max(1, Math.min(6, defenders));
        List<MonsterKind> out = new ArrayList<>();
        int common = switch (wave) {
            case 1 -> 3 + 2 * d;
            case 2 -> 3 + 2 * d;
            default -> 1 + d;
        };
        for (int i = 0; i < common; i++) {
            out.add(season.horde().get(i % season.horde().size()));
        }
        if (wave == 2) {
            for (int i = 0; i < 1 + d / 2; i++) {
                out.add(season.brute());
            }
        }
        if (wave >= WAVES) {
            out.add(season.boss());
        }
        return out;
    }

    /** Copper for everyone who fought, when the city holds, by the level of the horde. */
    public static long coins(int level) {
        return 400 + 25L * level;
    }
}
