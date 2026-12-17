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

    public enum Part { BODY, HEAD, TAIL, LEG, ARM, SIDE_LEG, CLAW, STINGER }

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

    public static final Skeleton WOLF = wolf("wolf");
    public static final Skeleton COLOSSUS = giant("colossus");

    public static final Skeleton SCORPION = new Skeleton(List.of(
            new Limb("scorpion_body", Part.BODY, 0, 0.4f, 0, 0),
            new Limb("scorpion_tail", Part.STINGER, 0, 0.5f, -0.5f, 0),
            new Limb("scorpion_claw", Part.CLAW, 0.34f, 0.4f, 0.5f, 0),
            new Limb("scorpion_claw", Part.CLAW, -0.34f, 0.4f, 0.5f, HALF),
            new Limb("scorpion_leg", Part.SIDE_LEG, 0.3f, 0.4f, 0.25f, 0),
            new Limb("scorpion_leg", Part.SIDE_LEG, 0.3f, 0.4f, 0, HALF),
            new Limb("scorpion_leg", Part.SIDE_LEG, 0.3f, 0.4f, -0.25f, 0),
            new Limb("scorpion_leg", Part.SIDE_LEG, -0.3f, 0.4f, 0.25f, 0),
            new Limb("scorpion_leg", Part.SIDE_LEG, -0.3f, 0.4f, 0, HALF),
            new Limb("scorpion_leg", Part.SIDE_LEG, -0.3f, 0.4f, -0.25f, 0)));

    private static Skeleton wolf(String name) {
        return new Skeleton(List.of(
                new Limb(name + "_body", Part.BODY, 0, 0.62f, 0, 0),
                new Limb(name + "_head", Part.HEAD, 0, 0.74f, 0.42f, 0),
                new Limb(name + "_tail", Part.TAIL, 0, 0.74f, -0.46f, 0),
                new Limb(name + "_leg", Part.LEG, 0.15f, 0.46f, 0.32f, 0),
                new Limb(name + "_leg", Part.LEG, -0.15f, 0.46f, 0.32f, HALF),
                new Limb(name + "_leg", Part.LEG, 0.15f, 0.46f, -0.34f, HALF),
                new Limb(name + "_leg", Part.LEG, -0.15f, 0.46f, -0.34f, 0)));
    }

    private static Skeleton giant(String name) {
        return new Skeleton(List.of(
                new Limb(name + "_body", Part.BODY, 0, 1.65f, 0, 0),
                new Limb(name + "_head", Part.HEAD, 0, 2.25f, 0.25f, 0),
                new Limb(name + "_arm", Part.ARM, 0.85f, 2.1f, 0, HALF),
                new Limb(name + "_arm", Part.ARM, -0.85f, 2.1f, 0, 0),
                new Limb(name + "_leg", Part.LEG, 0.36f, 1.1f, 0, 0),
                new Limb(name + "_leg", Part.LEG, -0.36f, 1.1f, 0, HALF)));
    }

    public static Skeleton of(String body) {
        return switch (body) {
            case "wolf" -> WOLF;
            case "hyena", "icewolf", "panther" -> wolf(body);
            case "colossus" -> COLOSSUS;
            case "yeti", "troll", "magma" -> giant(body);
            case "scorpion" -> SCORPION;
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
        if (limb.part != Part.LEG && limb.part != Part.SIDE_LEG) {
            at.y += 0.04f * pace * (float) Math.abs(Math.sin(stride)) + 0.01f * (float) Math.sin(time * 2);
        }
        // Turning about X by a negative angle lifts whatever points forward or hangs down to the front.
        switch (limb.part) {
            case LEG -> turn.rotateX(0.75f * pace * swing);
            case ARM -> turn.rotateX(0.55f * pace * swing - 2.2f * strike);
            case HEAD -> turn.rotateY(0.12f * (float) Math.sin(time * 0.9f) * (1 - pace)).rotateX(0.08f * pace * swing - 0.7f * strike);
            case TAIL -> turn.rotateY(0.35f * (float) Math.sin(time * 3)).rotateX(0.35f * pace);
            // The model reaches out to the left; on the right it's turned around.
            case SIDE_LEG -> turn.rotateY((limb.x < 0 ? HALF : 0) + 0.45f * pace * swing + 0.9f * limb.z * (limb.x < 0 ? 1 : -1))
                    .rotateZ(0.2f * pace * Math.max(0, (float) Math.cos(stride + limb.phase)));
            case CLAW -> turn.rotateY((limb.x < 0 ? -1 : 1) * (0.15f + 0.1f * (float) Math.sin(time * 1.5f + limb.phase) - 0.4f * strike)).rotateX(-0.3f * strike);
            case STINGER -> turn.rotateY(0.12f * (float) Math.sin(time * 1.3f)).rotateX(0.05f * (float) Math.sin(time * 2) + 0.6f * strike);
            case BODY -> {
            }
        }
        return new Pose(at, turn);
    }
}
