package dev.minigame.rpg.anim;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Samples an {@link AnimationClip} at a given time, producing the interpolated pose. Translation and
 * scale are linearly interpolated; rotation is spherically interpolated (slerp) so turns are smooth
 * and constant-speed. A looping clip wraps; a non-looping clip clamps to its ends. This is the pure
 * heart of the animation engine — the runtime rig just copies the result onto display entities.
 */
public final class AnimationSampler {

    private AnimationSampler() {
    }

    /** Returns the pose of {@code clip} at {@code time} seconds (as a {@link Keyframe}). */
    public static Keyframe sample(AnimationClip clip, double time) {
        List<Keyframe> frames = clip.keyframes();
        double duration = clip.duration();
        if (frames.size() == 1 || duration <= 0.0) {
            return frames.get(0); // constant pose
        }

        double t;
        if (clip.loop()) {
            t = time % duration;
            if (t < 0) {
                t += duration;
            }
        } else {
            t = Math.max(0.0, Math.min(duration, time));
        }

        // Find the segment [a, b] that contains t.
        Keyframe a = frames.get(0);
        Keyframe b = frames.get(frames.size() - 1);
        for (int i = 0; i < frames.size() - 1; i++) {
            Keyframe lo = frames.get(i);
            Keyframe hi = frames.get(i + 1);
            if (t >= lo.time() && t <= hi.time()) {
                a = lo;
                b = hi;
                break;
            }
        }

        double span = b.time() - a.time();
        float f = span <= 0 ? 0f : (float) ((t - a.time()) / span);

        Vector3f translation = new Vector3f(a.translation()).lerp(b.translation(), f);
        Vector3f scale = new Vector3f(a.scale()).lerp(b.scale(), f);
        Quaternionf rotation = new Quaternionf(a.rotation()).slerp(b.rotation(), f);
        return new Keyframe(t, translation, rotation, scale);
    }
}
