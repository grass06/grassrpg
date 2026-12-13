package dev.minigame.rpg.anim;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnimationSamplerTest {

    private static Keyframe kf(double t, float x, float scale) {
        return new Keyframe(t, new Vector3f(x, 0, 0), new Quaternionf(), new Vector3f(scale, scale, scale));
    }

    @Test
    void samplingAtAKeyframeReturnsThatKeyframe() {
        AnimationClip clip = new AnimationClip("test", List.of(kf(0, 0, 1), kf(1, 10, 2)), false);
        Keyframe at0 = AnimationSampler.sample(clip, 0.0);
        assertEquals(0f, at0.translation().x(), 1e-5);
        assertEquals(1f, at0.scale().x(), 1e-5);

        Keyframe at1 = AnimationSampler.sample(clip, 1.0);
        assertEquals(10f, at1.translation().x(), 1e-5);
        assertEquals(2f, at1.scale().x(), 1e-5);
    }

    @Test
    void midpointInterpolatesLinearly() {
        AnimationClip clip = new AnimationClip("test", List.of(kf(0, 0, 1), kf(1, 10, 3)), false);
        Keyframe mid = AnimationSampler.sample(clip, 0.5);
        assertEquals(5f, mid.translation().x(), 1e-5);
        assertEquals(2f, mid.scale().x(), 1e-5);
    }

    @Test
    void nonLoopingClampsBeyondTheEnds() {
        AnimationClip clip = new AnimationClip("test", List.of(kf(0, 0, 1), kf(1, 10, 2)), false);
        assertEquals(0f, AnimationSampler.sample(clip, -5.0).translation().x(), 1e-5);
        assertEquals(10f, AnimationSampler.sample(clip, 99.0).translation().x(), 1e-5);
    }

    @Test
    void loopingWrapsAround() {
        // duration 2s, loop: t=2.5 wraps to 0.5
        AnimationClip clip = new AnimationClip("test", List.of(kf(0, 0, 1), kf(2, 20, 1)), true);
        assertEquals(5f, AnimationSampler.sample(clip, 2.5).translation().x(), 1e-5);
        assertEquals(5f, AnimationSampler.sample(clip, 0.5).translation().x(), 1e-5);
    }

    @Test
    void rotationInterpolatesToTheHalfwayAngle() {
        Quaternionf start = new Quaternionf();
        Quaternionf end = new Quaternionf().rotateY((float) Math.PI / 2); // 90°
        AnimationClip clip = new AnimationClip("spin", List.of(
                new Keyframe(0, new Vector3f(), start, new Vector3f(1, 1, 1)),
                new Keyframe(1, new Vector3f(), end, new Vector3f(1, 1, 1))), false);
        Keyframe mid = AnimationSampler.sample(clip, 0.5);
        Quaternionf expected = new Quaternionf().rotateY((float) Math.PI / 4); // 45°
        assertEquals(expected.x, mid.rotation().x, 1e-4);
        assertEquals(expected.y, mid.rotation().y, 1e-4);
        assertEquals(expected.z, mid.rotation().z, 1e-4);
        assertEquals(expected.w, mid.rotation().w, 1e-4);
    }

    @Test
    void aSingleKeyframeClipIsAConstantPose() {
        AnimationClip clip = new AnimationClip("pose", List.of(kf(0, 7, 1)), true);
        assertEquals(7f, AnimationSampler.sample(clip, 0.0).translation().x(), 1e-5);
        assertEquals(7f, AnimationSampler.sample(clip, 123.0).translation().x(), 1e-5);
    }

    @Test
    void clipRejectsEmptyKeyframes() {
        assertThrows(IllegalArgumentException.class, () -> new AnimationClip("empty", List.of(), false));
    }
}
