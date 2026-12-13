package dev.minigame.rpg.anim;

import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;

/**
 * Drives a single display entity from an {@link AnimationClip}: each advance step samples the clip
 * and pushes the resulting pose onto the entity, using Minecraft's transform interpolation so motion
 * between keyframes is smooth. The runtime bridge between the pure sampler and the world.
 *
 * <p>A full humanoid rig will hold several of these (one per body part) sharing a clock; the combat
 * dummy uses one.
 */
public final class AnimatedRig {

    private final Display display;
    private final int interpolationTicks;
    private AnimationClip clip;
    private double timeSeconds;

    public AnimatedRig(Display display, int interpolationTicks) {
        this.display = display;
        this.interpolationTicks = interpolationTicks;
    }

    public void play(AnimationClip clip) {
        this.clip = clip;
        this.timeSeconds = 0.0;
    }

    /** Advances the clip by {@code dtSeconds} and applies the sampled pose. */
    public void advance(double dtSeconds) {
        if (clip == null || !display.isValid()) {
            return;
        }
        timeSeconds += dtSeconds;
        Keyframe pose = AnimationSampler.sample(clip, timeSeconds);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(interpolationTicks);
        display.setTransformation(new Transformation(
                pose.translation(), pose.rotation(), pose.scale(), new Quaternionf()));
    }

    public Display display() {
        return display;
    }
}
