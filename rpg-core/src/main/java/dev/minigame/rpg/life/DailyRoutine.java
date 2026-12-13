package dev.minigame.rpg.life;

import java.util.ArrayList;
import java.util.List;

/**
 * An NPC's day as a set of {@link TimeBlock}s. {@link #activityAt(int)} returns the block covering a
 * given hour; if the blocks leave a gap, the NPC is assumed to {@link Activity#WANDER} around the
 * village. Blocks should not overlap (the first match wins if they do).
 */
public final class DailyRoutine {

    private final List<TimeBlock> blocks;

    public DailyRoutine(List<TimeBlock> blocks) {
        this.blocks = List.copyOf(blocks);
    }

    public TimeBlock activityAt(int hour) {
        int h = Math.floorMod(hour, 24);
        for (TimeBlock block : blocks) {
            if (block.covers(h)) {
                return block;
            }
        }
        return new TimeBlock(h, (h + 1) % 24 == 0 ? 24 : (h + 1), Activity.WANDER, "the village");
    }

    public List<TimeBlock> blocks() {
        return blocks;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private final List<TimeBlock> blocks = new ArrayList<>();

        public Builder block(int startHour, int endHour, Activity activity, String place) {
            blocks.add(new TimeBlock(startHour, endHour, activity, place));
            return this;
        }

        public DailyRoutine build() {
            return new DailyRoutine(blocks);
        }
    }
}
