package dev.minigame.rpg.anim;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One authored pose at a point in time: where a rig part sits (translation), how it's turned
 * (rotation) and its size (scale). Times are in seconds from the start of the clip. The vectors and
 * quaternion are stored by reference — treat a Keyframe as immutable and don't mutate them in place.
 */
public record Keyframe(double time, Vector3f translation, Quaternionf rotation, Vector3f scale) {

    public Keyframe {
        if (translation == null || rotation == null || scale == null) {
            throw new IllegalArgumentException("translation, rotation and scale are required");
        }
    }
}
