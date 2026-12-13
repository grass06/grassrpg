package dev.minigame.rpg.npc;

import dev.minigame.rpg.life.Anchors;
import dev.minigame.rpg.life.NpcIdentity;
import dev.minigame.rpg.life.Point;
import dev.minigame.rpg.life.TimeBlock;
import dev.minigame.rpg.life.Walker;
import dev.minigame.rpg.life.Routines;
import dev.minigame.rpg.life.Village;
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
import org.bukkit.entity.TextDisplay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
    public static final String SHOP_TAG = "grassrpg_shop";

    /** The lives of all NPCs (family, routines, personalities). */
    private final Village village = new Village();
    /** Maps a spawned talking-NPC entity to its identity id in the {@link #village}. */
    private final Map<UUID, UUID> talkerIdentity = new ConcurrentHashMap<>();

    /** The routine place name every villager's home goes by. */
    private static final String HOME_PLACE = "home";
    /** Run {@link #tickRoutines} this often (ticks); each run is one walking step. */
    public static final int ROUTINE_PERIOD = 20;
    /** Blocks walked per step: a relaxed ~3 blocks a second. */
    private static final double STRIDE = 3.0;

    /** A talking NPC that walks its routine, keyed by identity id. */
    private static final class Resident {
        final UUID identityId;
        final String name;
        final Figure figure;
        final Anchors anchors;
        Point at;
        String shownStatus = "";

        Resident(UUID identityId, String name, Figure figure, Anchors anchors, Point at) {
            this.identityId = identityId;
            this.name = name;
            this.figure = figure;
            this.anchors = anchors;
            this.at = at;
        }
    }

    private final Map<UUID, Resident> residents = new ConcurrentHashMap<>();
    private volatile Location tavern;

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
        talkerIdentity.clear();
        residents.clear();
    }

    /** Spawns a baker NPC at the given location (facing the location's yaw). */
    public void spawnBaker(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        ItemDisplay rig = world.spawn(location, ItemDisplay.class, display -> {
            // Custom look from the resource pack (falls back to a plain paper item until the pack loads).
            display.setItemStack(dev.minigame.rpg.visual.PackTextures.paper(
                    dev.minigame.rpg.visual.PackTextures.NPC_BAKER));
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
     * Spawns a talking NPC (sprite, nameplate and hitbox) where it will work, and gives it a life: an {@link NpcIdentity} with a personality, a daily routine and a small
     * family, all recorded in the {@link #village}. Right-clicking it starts a typed conversation; the
     * conversation layer builds the persona fresh from the village via {@link #identityIdFor}. Its
     * workplace is the spawn point; {@link #tickRoutines} walks it between work, home and the tavern.
     */
    public Interaction spawnTalker(Location location, String name, String role) {
        World world = location.getWorld();
        if (world == null) {
            return null;
        }
        NpcIdentity identity = new NpcIdentity(UUID.randomUUID(), name, role, 38);
        String workplace = "the " + role + "'s workplace";
        village.add(identity, "friendly, talkative and rooted in village life",
                Routines.villager(HOME_PLACE, workplace));
        village.generateFamily(identity, name + "'s spouse", name + "'s child", HOME_PLACE);

        Figure figure = spawnFigure(location, cmdForRole(role), name, TALKER_TAG);
        talkerIdentity.put(figure.hitbox().getUniqueId(), identity.id());
        Point here = toPoint(location);
        residents.put(identity.id(), new Resident(identity.id(), name, figure,
                new Anchors(HOME_PLACE, workplace, here), here));
        return figure.hitbox();
    }

    /**
     * Spawns a merchant: a shopkeeper figure whose right-click opens the market screen. Merchants
     * don't hold conversations — they're the town's trading post.
     */
    public Interaction spawnMerchant(Location location, String name) {
        if (location.getWorld() == null) {
            return null;
        }
        return spawnFigure(location, dev.minigame.rpg.visual.PackTextures.NPC_MERCHANT, name, SHOP_TAG).hitbox();
    }

    /** True if {@code clicked} is a merchant's hitbox. */
    public boolean isMerchant(Entity clicked) {
        return clicked.getScoreboardTags().contains(SHOP_TAG);
    }

    /** The three entities that make up a standing NPC. */
    private record Figure(ItemDisplay body, TextDisplay plate, Interaction hitbox) {
        boolean valid() {
            return body.isValid() && plate.isValid() && hitbox.isValid();
        }

        /** Moves the whole figure; the display parts glide there over {@code ticks}. */
        void moveTo(Location to, int ticks) {
            body.setTeleportDuration(ticks);
            plate.setTeleportDuration(ticks);
            body.teleport(to);
            plate.teleport(to);
            hitbox.teleport(to);
        }
    }

    /**
     * The shared body of a standing NPC: a paper-carried custom-model sprite that always faces the
     * viewer (VERTICAL billboard, so the flat art never shows its edge), a floating nameplate, and an
     * invisible {@link Interaction} hitbox tagged with {@code roleTag}.
     */
    private Figure spawnFigure(Location location, int customModelData, String name, String roleTag) {
        World world = location.getWorld();
        ItemDisplay body = world.spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(dev.minigame.rpg.visual.PackTextures.paper(customModelData));
            display.setBillboard(Display.Billboard.VERTICAL);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 1.0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(1.6f, 1.6f, 1.6f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)));
            display.addScoreboardTag(NPC_TAG);
        });
        TextDisplay plate = world.spawn(location, TextDisplay.class, p -> {
            p.text(Component.text(name));
            p.setBillboard(Display.Billboard.CENTER);
            p.setTransformation(new Transformation(
                    new Vector3f(0f, 2.2f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(1f, 1f, 1f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)));
            p.addScoreboardTag(NPC_TAG);
        });
        Interaction hitbox = world.spawn(location, Interaction.class, h -> {
            h.setInteractionWidth(1.0f);
            h.setInteractionHeight(2.0f);
            h.setResponsive(true);
            h.addScoreboardTag(NPC_TAG);
            h.addScoreboardTag(roleTag);
        });
        return new Figure(body, plate, hitbox);
    }

    /** Maps an NPC role string to its resource-pack custom_model_data, defaulting to a villager. */
    private static int cmdForRole(String role) {
        String r = role == null ? "" : role.toLowerCase(java.util.Locale.ROOT);
        return switch (r) {
            case "baker" -> dev.minigame.rpg.visual.PackTextures.NPC_BAKER;
            case "cook", "chef" -> dev.minigame.rpg.visual.PackTextures.NPC_COOK;
            case "blacksmith", "smith" -> dev.minigame.rpg.visual.PackTextures.NPC_BLACKSMITH;
            case "merchant", "trader", "shopkeeper" -> dev.minigame.rpg.visual.PackTextures.NPC_MERCHANT;
            case "guard", "soldier" -> dev.minigame.rpg.visual.PackTextures.NPC_GUARD;
            case "king" -> dev.minigame.rpg.visual.PackTextures.NPC_KING;
            default -> dev.minigame.rpg.visual.PackTextures.NPC_VILLAGER_MAN;
        };
    }

    /** The village the NPCs live in (identities, relationships, routines). */
    public Village village() {
        return village;
    }

    /**
     * One walking step for every resident: work out where its routine wants it this hour, show what
     * it is doing on its nameplate, and step it toward that place. NPCs someone is talking to hold
     * still ({@code engaged}), as do NPCs whose next step lies in an unloaded chunk.
     */
    public void tickRoutines(java.util.function.Predicate<UUID> engaged) {
        residents.values().removeIf(r -> !r.figure.valid());
        for (Resident r : residents.values()) {
            World world = r.figure.body().getWorld();
            int hour = Routines.hourFromDaytimeTicks(world.getTime());
            TimeBlock block = village.routine(r.identityId).activityAt(hour);
            Point target = r.anchors.resolve(block.place(), tavernIn(world));
            boolean arrived = Walker.arrived(r.at, target);
            boolean busy = engaged.test(r.identityId);
            setStatus(r, busy ? "chatting" : arrived ? block.activity().label() : "on the way");
            if (arrived || busy) {
                continue;
            }
            Point next = Walker.step(r.at, target, STRIDE);
            if (!world.isChunkLoaded((int) Math.floor(next.x()) >> 4, (int) Math.floor(next.z()) >> 4)) {
                continue;
            }
            double y = groundY(world, next);
            r.at = new Point(next.x(), y, next.z());
            r.figure.moveTo(new Location(world, next.x(), y, next.z()), ROUTINE_PERIOD);
        }
    }

    private void setStatus(Resident r, String status) {
        if (status.equals(r.shownStatus)) {
            return;
        }
        r.shownStatus = status;
        r.figure.plate().text(Component.text(r.name)
                .append(Component.newline())
                .append(Component.text(status, NamedTextColor.GRAY)));
    }

    /** Sets the home of the nearest resident within {@code radius} blocks; returns its name. */
    public Optional<String> setHomeOfNearest(Location home, double radius) {
        Resident nearest = null;
        double best = radius * radius;
        for (Resident r : residents.values()) {
            Location loc = r.figure.body().getLocation();
            if (loc.getWorld() != home.getWorld()) {
                continue;
            }
            double d = loc.distanceSquared(home);
            if (d <= best) {
                best = d;
                nearest = r;
            }
        }
        if (nearest == null) {
            return Optional.empty();
        }
        nearest.anchors.setHome(toPoint(home));
        return Optional.of(nearest.name);
    }

    /** Sets the village tavern every resident gathers at in the evening. */
    public void setTavern(Location tavern) {
        this.tavern = tavern.clone();
    }

    private Optional<Point> tavernIn(World world) {
        Location t = tavern;
        return t != null && t.getWorld() == world ? Optional.of(toPoint(t)) : Optional.empty();
    }

    /**
     * The standing height near {@code p}: the first spot within a few blocks of the interpolated
     * height with a solid block underfoot and two passable blocks for the body. Keeps walkers on
     * floors indoors (unlike the world's highest block, which would put them on the roof).
     */
    private static double groundY(World world, Point p) {
        int x = (int) Math.floor(p.x());
        int z = (int) Math.floor(p.z());
        int base = (int) Math.floor(p.y());
        for (int dy = 2; dy >= -4; dy--) {
            int feet = base + dy;
            if (world.getBlockAt(x, feet - 1, z).getType().isSolid()
                    && world.getBlockAt(x, feet, z).isPassable()
                    && world.getBlockAt(x, feet + 1, z).isPassable()) {
                return feet;
            }
        }
        return p.y();
    }

    private static Point toPoint(Location l) {
        return new Point(l.getX(), l.getY(), l.getZ());
    }

    /** The identity id of a talking NPC, if {@code clicked} is one. */
    public Optional<UUID> identityIdFor(Entity clicked) {
        if (!clicked.getScoreboardTags().contains(TALKER_TAG)) {
            return Optional.empty();
        }
        return Optional.ofNullable(talkerIdentity.get(clicked.getUniqueId()));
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
