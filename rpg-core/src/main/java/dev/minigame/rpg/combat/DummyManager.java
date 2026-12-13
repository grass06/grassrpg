package dev.minigame.rpg.combat;

import dev.minigame.rpg.anim.AnimatedRig;
import dev.minigame.rpg.anim.AnimationClip;
import dev.minigame.rpg.anim.Keyframe;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Spawns and ticks adaptive combat dummies. A dummy is a {@link BlockDisplay} target block on a
 * gentle idle sway (proving {@link AnimatedRig} in the world) plus an {@link Interaction} hitbox the
 * player attacks. Tagged for cleanup like NPCs.
 */
public final class DummyManager {

    public static final String DUMMY_TAG = "grassrpg_dummy";
    /** Shared with NpcManager so one sweep clears every GrassRPG entity. */
    public static final String ENTITY_TAG = "grassrpg_npc";

    private static final int TICK_PERIOD = 2;              // run every 2 ticks
    private static final double DT_SECONDS = TICK_PERIOD / 20.0;

    private final ProfileService profiles;
    private final XpCurve curve;
    private final Random rng = new Random();
    private final List<CombatDummy> dummies = new ArrayList<>();

    public DummyManager(ProfileService profiles, XpCurve curve) {
        this.profiles = profiles;
        this.curve = curve;
    }

    public int tickPeriod() {
        return TICK_PERIOD;
    }

    public void spawnDummy(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        ItemDisplay display = world.spawn(location, ItemDisplay.class, d -> {
            d.setItemStack(dev.minigame.rpg.visual.PackTextures.paper(
                    dev.minigame.rpg.visual.PackTextures.COMBAT_DUMMY));
            d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setInterpolationDelay(0);
            d.addScoreboardTag(ENTITY_TAG);
            d.addScoreboardTag(DUMMY_TAG);
        });
        Interaction hitbox = world.spawn(location.clone().add(0, 0, 0), Interaction.class, i -> {
            i.setInteractionWidth(1.2f);
            i.setInteractionHeight(1.6f);
            i.setResponsive(true);
            i.addScoreboardTag(ENTITY_TAG);
            i.addScoreboardTag(DUMMY_TAG);
        });

        AnimatedRig rig = new AnimatedRig(display, TICK_PERIOD);
        rig.play(idleSway());
        dummies.add(new CombatDummy(rig, hitbox));
    }

    /** Call every {@link #TICK_PERIOD} ticks. */
    public void tick() {
        dummies.removeIf(d -> {
            if (!d.isValid()) {
                return true;
            }
            d.tick(DT_SECONDS, profiles, curve, rng);
            return false;
        });
    }

    public void despawnAll(Iterable<World> worlds) {
        for (CombatDummy d : dummies) {
            d.remove();
        }
        dummies.clear();
        for (World world : worlds) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(DUMMY_TAG)) {
                    e.remove();
                }
            }
        }
    }

    /** A subtle left/right sway so the dummy reads as "alive" without spinning like a drop. */
    private static AnimationClip idleSway() {
        float lean = (float) Math.toRadians(8.0);
        Vector3f center = new Vector3f(0.0f, 1.0f, 0.0f); // raise the sprite to body height (ItemDisplay is centered)
        Vector3f scale = new Vector3f(1.6f, 1.6f, 1.6f);
        return new AnimationClip("dummy_idle", List.of(
                new Keyframe(0.0, new Vector3f(center), new Quaternionf().rotateY(-lean), new Vector3f(scale)),
                new Keyframe(1.5, new Vector3f(center), new Quaternionf().rotateY(lean), new Vector3f(scale)),
                new Keyframe(3.0, new Vector3f(center), new Quaternionf().rotateY(-lean), new Vector3f(scale))),
                true);
    }
}
