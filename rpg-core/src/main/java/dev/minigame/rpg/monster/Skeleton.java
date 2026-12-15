package dev.minigame.rpg.monster;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * The limbs of a beast and how they move: where each is hinged (in blocks, with the beast facing +Z),
 * and the swing that takes it through walking, striking and standing around. Every limb is a model of
 * its own whose middle is the hinge.
 */
public record Skeleton(List<Limb> limbs) {

    public enum Part { BODY, HEAD, TAIL, LEG, ARM }

    /**
     * @param model under {@code item/beast/} in the pack
     * @param phase where in the stride this limb is, in radians
     */
    public record Limb(String model, Part part, float x, float y, float z, float phase) {
    }

    /** Where a limb is and how it's turned, before the beast's own heading and size. */
    public record Pose(Vector3f at, Quaternionf turn) {
    }

    private static final float HALF = (float) Math.PI;

    public static final Skeleton WOLF = new Skeleton(List.of(
            new Limb("wolf_body", Part.BODY, 0, 0.62f, 0, 0),
            new Limb("wolf_head", Part.HEAD, 0, 0.74f, 0.42f, 0),
            new Limb("wolf_tail", Part.TAIL, 0, 0.74f, -0.46f, 0),
            new Limb("wolf_leg", Part.LEG, 0.15f, 0.46f, 0.32f, 0),
            new Limb("wolf_leg", Part.LEG, -0.15f, 0.46f, 0.32f, HALF),
            new Limb("wolf_leg", Part.LEG, 0.15f, 0.46f, -0.34f, HALF),
            new Limb("wolf_leg", Part.LEG, -0.15f, 0.46f, -0.34f, 0)));

    public static final Skeleton COLOSSUS = new Skeleton(List.of(
            new Limb("colossus_body", Part.BODY, 0, 1.65f, 0, 0),
            new Limb("colossus_head", Part.HEAD, 0, 2.25f, 0.25f, 0),
            new Limb("colossus_arm", Part.ARM, 0.85f, 2.1f, 0, HALF),
            new Limb("colossus_arm", Part.ARM, -0.85f, 2.1f, 0, 0),
            new Limb("colossus_leg", Part.LEG, 0.36f, 1.1f, 0, 0),
            new Limb("colossus_leg", Part.LEG, -0.36f, 1.1f, 0, HALF)));

    public static Skeleton of(String body) {
        return switch (body) {
            case "wolf" -> WOLF;
            case "colossus" -> COLOSSUS;
            default -> throw new IllegalArgumentException("no such beast: " + body);
        };
    }

    /**
     * @param stride how far into its walk, in radians
     * @param pace   0 standing, 1 running
     * @param strike 1 at the moment of a blow, fading to 0
     * @param time   seconds alive, for breathing and wagging
     */
    public static Pose pose(Limb limb, float stride, float pace, float strike, float time) {
        Vector3f at = new Vector3f(limb.x, limb.y, limb.z);
        Quaternionf turn = new Quaternionf();
        float swing = (float) Math.sin(stride + limb.phase);
        if (limb.part != Part.LEG) {
            at.y += 0.04f * pace * (float) Math.abs(Math.sin(stride)) + 0.01f * (float) Math.sin(time * 2);
        }
        // Turning about X by a negative angle lifts whatever points forward or hangs down to the front.
        switch (limb.part) {
            case LEG -> turn.rotateX(0.75f * pace * swing);
            case ARM -> turn.rotateX(0.55f * pace * swing - 2.2f * strike);
            case HEAD -> turn.rotateY(0.12f * (float) Math.sin(time * 0.9f) * (1 - pace)).rotateX(0.08f * pace * swing - 0.7f * strike);
            case TAIL -> turn.rotateY(0.35f * (float) Math.sin(time * 3)).rotateX(0.35f * pace);
            case BODY -> {
            }
        }
        return new Pose(at, turn);
    }
}
