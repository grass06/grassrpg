package dev.minigame.rpg.npc;

import dev.minigame.rpg.dialogue.NpcPersona;
import dev.minigame.rpg.job.Baker;
import dev.minigame.rpg.job.Job;
import dev.minigame.rpg.job.Jobs;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spawns and drives the RPG's display-entity NPCs. This is a slice of the full animation engine
 * (project 2): it proves the path — a visible {@link ItemDisplay} rig driven by a per-tick
 * procedural idle (a slow yaw spin plus a gentle vertical bob), with an invisible {@link Interaction}
 * entity as the clickable hitbox. The baker NPC bakes for whoever right-clicks it.
 *
 * <p>NPCs are not persisted yet; they are spawned on demand and cleaned up on disable. Everything is
 * tagged with {@link #NPC_TAG} so orphans from a previous run can be swept on startup.
 */
public final class NpcManager {

    public static final String NPC_TAG = "grassrpg_npc";
    public static final String BAKER_TAG = "grassrpg_baker";
    public static final String TALKER_TAG = "grassrpg_talker";

    /** Personas for talking NPCs, keyed by the NPC entity's UUID. */
    private final Map<UUID, NpcPersona> personas = new ConcurrentHashMap<>();

    private final ProfileService profiles;
    private final XpCurve curve;

    /** The visible rigs we animate each tick. */
    private final List<Display> rigs = new ArrayList<>();
    private int tick;

    public NpcManager(ProfileService profiles, XpCurve curve) {
        this.profiles = profiles;
        this.curve = curve;
    }

    /**
     * Removes every GrassRPG NPC entity (rigs and hitboxes) across the given worlds, matched by tag.
     * Used both on startup (to sweep orphans from a previous run) and on disable (to clean up ours).
     */
    public void despawnAll(Iterable<World> worlds) {
        for (World world : worlds) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(NPC_TAG)) {
                    e.remove();
                }
            }
        }
        rigs.clear();
        personas.clear();
    }

    /** Spawns a baker NPC at the given location (facing the location's yaw). */
    public void spawnBaker(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        ItemDisplay rig = world.spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(new ItemStack(Material.BREAD));
            display.setBillboard(Display.Billboard.FIXED);
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ANIMATION_PERIOD);
            display.addScoreboardTag(NPC_TAG);
            display.setTransformation(idleTransform(0));
        });

        world.spawn(location, Interaction.class, hitbox -> {
            hitbox.setInteractionWidth(1.0f);
            hitbox.setInteractionHeight(2.0f);
            hitbox.setResponsive(true);
            hitbox.addScoreboardTag(NPC_TAG);
            hitbox.addScoreboardTag(BAKER_TAG);
        });

        rigs.add(rig);
    }

    /**
     * Spawns a talking NPC — a configured {@link Villager} (no AI, invulnerable, silent, persistent)
     * carrying a {@link NpcPersona}. Right-clicking it starts a typed conversation (handled by the
     * conversation layer, which looks the persona up via {@link #personaFor}).
     */
    public Villager spawnTalker(Location location, NpcPersona persona) {
        World world = location.getWorld();
        if (world == null) {
            return null;
        }
        Villager npc = world.spawn(location, Villager.class, v -> {
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setCollidable(false);
            v.setRemoveWhenFarAway(false);
            v.customName(net.kyori.adventure.text.Component.text(persona.name()));
            v.setCustomNameVisible(true);
            v.addScoreboardTag(NPC_TAG);
            v.addScoreboardTag(TALKER_TAG);
        });
        personas.put(npc.getUniqueId(), persona);
        return npc;
    }

    /** The persona of a talking NPC, if {@code clicked} is one. */
    public Optional<NpcPersona> personaFor(Entity clicked) {
        if (!clicked.getScoreboardTags().contains(TALKER_TAG)) {
            return Optional.empty();
        }
        return Optional.ofNullable(personas.get(clicked.getUniqueId()));
    }

    private static final int ANIMATION_PERIOD = 10; // ticks between keyframes

    /** Call every {@link #ANIMATION_PERIOD} ticks to advance the procedural idle. */
    public void tickAnimations() {
        tick++;
        rigs.removeIf(d -> !d.isValid());
        for (Display rig : rigs) {
            rig.setInterpolationDelay(0);
            rig.setInterpolationDuration(ANIMATION_PERIOD);
            rig.setTransformation(idleTransform(tick));
        }
    }

    /** A slow yaw spin plus a gentle bob — computed, not pre-baked, so it reads as "procedural". */
    private static Transformation idleTransform(int tick) {
        float yaw = (float) (tick * Math.PI / 8.0); // ~quarter turn per keyframe
        float bob = (float) (0.12 * Math.sin(tick * Math.PI / 8.0));
        return new Transformation(
                new Vector3f(0f, 1.0f + bob, 0f),          // float at ~chest height, bobbing
                new AxisAngle4f(yaw, 0f, 1f, 0f),           // spin about Y
                new Vector3f(1.4f, 1.4f, 1.4f),             // a bit larger than a dropped item
                new AxisAngle4f(0f, 0f, 1f, 0f));
    }

    /**
     * Handles a right-click on an entity. If it's one of our baker NPCs, bakes for the player and
     * returns true; otherwise returns false so the event is left alone.
     */
    public boolean handleRightClick(Player player, Entity clicked) {
        if (!clicked.getScoreboardTags().contains(BAKER_TAG)) {
            return false;
        }
        PlayerProfile profile = profiles.get(player.getUniqueId())
                .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
        Job job = Jobs.byId(profile.jobId()).orElse(null);
        if (job == null || !job.id().equals(Jobs.BAKER.id())) {
            player.sendRichMessage("<yellow>The baker says: <gray>\"Come back when you're a baker — <white>/rpg job join baker<gray>.\"");
            return true;
        }
        int level = profile.skills().get(Baker.SKILL).level(curve);
        Baker.BakeResult result = Baker.bake(level);
        player.getInventory().addItem(new ItemStack(Material.BREAD, result.loaves()));
        LevelUp up = profile.skills().addXp(Baker.SKILL, result.xp(), curve);
        player.sendRichMessage("<green>You baked <white>" + result.loaves() + " bread<green> with the baker (+"
                + result.xp() + " xp).");
        if (up.leveledUp()) {
            player.sendRichMessage("<gold>Baking leveled up to <yellow>" + up.toLevel() + "<gold>!");
        }
        return true;
    }
}
