package dev.minigame.rpg.anim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * An ordered set of {@link Keyframe}s forming one animation (idle, walk, attack…). Keyframes are
 * sorted by time on construction; the clip's duration is its last keyframe's time. A looping clip
 * repeats; a non-looping one holds its final pose.
 */
public final class AnimationClip {

    private final String name;
    private final List<Keyframe> keyframes;
    private final boolean loop;
    private final double duration;

    public AnimationClip(String name, List<Keyframe> keyframes, boolean loop) {
        if (keyframes == null || keyframes.isEmpty()) {
            throw new IllegalArgumentException("an animation clip needs at least one keyframe");
        }
        List<Keyframe> sorted = new ArrayList<>(keyframes);
        sorted.sort(Comparator.comparingDouble(Keyframe::time));
        this.name = name;
        this.keyframes = List.copyOf(sorted);
        this.loop = loop;
        this.duration = sorted.get(sorted.size() - 1).time();
    }

    public String name() {
        return name;
    }

    public List<Keyframe> keyframes() {
        return keyframes;
    }

    public boolean loop() {
        return loop;
    }

    public double duration() {
        return duration;
    }
}
