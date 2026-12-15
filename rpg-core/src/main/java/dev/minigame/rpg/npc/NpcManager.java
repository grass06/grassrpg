package dev.minigame.rpg.npc;

import dev.minigame.rpg.life.Anchors;
import dev.minigame.rpg.life.CityRoster;
import dev.minigame.rpg.life.DailyRoutine;
import dev.minigame.rpg.life.NpcIdentity;
import dev.minigame.rpg.life.Point;
import dev.minigame.rpg.life.RelationType;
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
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Door;
import io.papermc.paper.entity.LookAnchor;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * Spawns and drives the RPG's NPCs. Each NPC is a {@link Mannequin}: a full player-model body
 * wearing an original skin from the resource pack (chosen by {@link NpcLook} from its role and
 * name), holding its trade's tool, with its name and what it's doing shown above its head. Residents
 * walk their daily routine a few centimetres a tick, so the client plays a real walk cycle, and NPCs
 * standing still turn to look at players who come close.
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
    /** Run {@link #tickRoutines} this often (ticks); each run re-plans where everyone is headed. */
    public static final int ROUTINE_PERIOD = 20;
    /** Blocks walked per tick by {@link #tickMotion}: an unhurried ~2.4 blocks a second. */
    private static final double WALK_SPEED = 0.12;
    /** How fast a guard goes after a monster. */
    private static final double RUN_SPEED = 0.28;
    /** A guard's reach, and the ticks between two blows. */
    private static final double REACH = 2.6;
    private static final int BLOW_PERIOD = 14;
    /** NPCs standing still look at players within this many blocks. */
    private static final double LOOK_RADIUS = 6.0;
    /** How often (ticks) standing NPCs re-aim their gaze. */
    private static final int LOOK_PERIOD = 4;

    /** A talking NPC that walks its routine, keyed by identity id. */
    private static final class Resident {
        final UUID identityId;
        final String name;
        final Figure figure;
        final Anchors anchors;
        Point at;
        /** Where the routine wants it right now, or null when it has arrived or is busy. */
        Point walkTo;
        String shownStatus = "";
        /** Where this one spends the evening, if not at the village's tavern. */
        Point gather;
        /** Finds the way between two points; null to walk in a straight line. */
        BiFunction<Point, Point, List<Point>> way;
        /** Corners still to come after {@link #walkTo}. */
        final Deque<Point> path = new ArrayDeque<>();
        /** Where the path leads. */
        Point goal;
        /** A monster this guard is after, or null. */
        LivingEntity prey;
        int nextBlow;

        Resident(UUID identityId, String name, Figure figure, Anchors anchors, Point at) {
            this.identityId = identityId;
            this.name = name;
            this.figure = figure;
            this.anchors = anchors;
            this.at = at;
        }
    }

    private final Map<UUID, Resident> residents = new ConcurrentHashMap<>();
    /** Doors residents have opened, with the tick to close them again. */
    private final Map<Block, Integer> openDoors = new HashMap<>();
    private volatile Location tavern;

    private final ProfileService profiles;
    private final XpCurve curve;

    /** Every NPC body we spawned (residents, merchants, the baker), for the idle look-at. */
    private final List<Mannequin> bodies = new ArrayList<>();
    private int tick;

    public NpcManager(ProfileService profiles, XpCurve curve) {
        this.profiles = profiles;
        this.curve = curve;
    }

    /**
     * Removes every GrassRPG NPC entity across the given worlds, matched by tag.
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
        openDoors.keySet().forEach(door -> swing(door, false));
        openDoors.clear();
        bodies.clear();
        talkerIdentity.clear();
        residents.clear();
    }

    /** Spawns the baker NPC, who bakes for any baker who right-clicks it. */
    public void spawnBaker(Location location) {
        if (location.getWorld() == null) {
            return;
        }
        spawnFigure(location, NpcLook.of("baker", "Baker"), "Baker", "bakes for bakers", BAKER_TAG);
    }

    /**
     * Spawns a talking NPC where it will work, and gives it a life: an {@link NpcIdentity} with a personality, a daily routine and a small
     * family, all recorded in the {@link #village}. Right-clicking it starts a typed conversation; the
     * conversation layer builds the persona fresh from the village via {@link #identityIdFor}. Its
     * workplace is the spawn point; {@link #tickRoutines} walks it between work, home and the tavern.
     */
    public Entity spawnTalker(Location location, String name, String role) {
        World world = location.getWorld();
        if (world == null) {
            return null;
        }
        NpcIdentity identity = new NpcIdentity(UUID.randomUUID(), name, role, 38);
        String workplace = "the " + role + "'s workplace";
        village.add(identity, "friendly, talkative and rooted in village life",
                Routines.villager(HOME_PLACE, workplace));
        village.generateFamily(identity, name + "'s spouse", name + "'s child", HOME_PLACE);

        Figure figure = spawnFigure(location, NpcLook.of(role, name), name, role, TALKER_TAG);
        talkerIdentity.put(figure.body().getUniqueId(), identity.id());
        Point here = toPoint(location);
        residents.put(identity.id(), new Resident(identity.id(), name, figure,
                new Anchors(HOME_PLACE, workplace, here), here));
        return figure.body();
    }

    /**
     * Brings someone who lives in a city into the world, wherever their day has them right now. They
     * are never saved with the world; whoever spawned them decides when they come and go.
     *
     * @param way finds their way through the city, as corners ending at the destination
     */
    public Entity spawnCitizen(World world, CityRoster.Person p, String city, Point home, Point work, Point gather,
                               BiFunction<Point, Point, List<Point>> way) {
        String workplace = "work";
        DailyRoutine routine = p.stays() ? Routines.post(workplace) : Routines.villager(HOME_PLACE, workplace);
        Anchors anchors = new Anchors(HOME_PLACE, workplace, work);
        anchors.setHome(home);
        int hour = Routines.hourFromDaytimeTicks(world.getTime());
        Point at = anchors.resolve(routine.activityAt(hour).place(), Optional.of(gather));
        Location where = new Location(world, at.x(), at.y(), at.z());
        NpcLook look = NpcLook.of(p.role(), p.name());
        Figure figure = switch (p.service()) {
            case TALK -> spawnFigure(where, look, p.name(), p.role(), TALKER_TAG);
            case TRADE -> spawnFigure(where, look, p.name(), "merchant", SHOP_TAG);
            case BAKE -> spawnFigure(where, look, p.name(), "baker", BAKER_TAG);
        };
        figure.body().setPersistent(false);
        if (p.service() != CityRoster.Service.TALK) {
            return figure.body();
        }
        village.add(new NpcIdentity(p.id(), p.name(), p.role(), p.age()), p.nature() + "; lives in the city of " + city, routine);
        if (p.spouse() != null) {
            village.graph().link(p.id(), p.spouse(), RelationType.SPOUSE);
        }
        talkerIdentity.put(figure.body().getUniqueId(), p.id());
        Resident resident = new Resident(p.id(), p.name(), figure, anchors, at);
        resident.gather = gather;
        resident.way = way;
        residents.put(p.id(), resident);
        return figure.body();
    }

    /** Gives a citizen another job, if theirs has changed. */
    public void reassign(UUID identityId, String role, Point work, Point gather) {
        Resident r = residents.get(identityId);
        if (r == null) {
            return;
        }
        r.gather = gather;
        r.anchors.setWork(work);
        village.identity(identityId).filter(i -> !i.role().equals(role)).ifPresent(i ->
                village.add(new NpcIdentity(i.id(), i.name(), role, i.age()), village.personality(i.id()), village.routine(i.id())));
    }

    /** Takes an NPC out of the world. */
    public void remove(Entity body) {
        UUID identity = talkerIdentity.remove(body.getUniqueId());
        if (identity != null) {
            residents.remove(identity);
        }
        bodies.remove(body);
        body.remove();
    }

    /**
     * Spawns a merchant: a shopkeeper figure whose right-click opens the market screen. Merchants
     * don't hold conversations — they're the town's trading post.
     */
    public Entity spawnMerchant(Location location, String name) {
        if (location.getWorld() == null) {
            return null;
        }
        return spawnFigure(location, NpcLook.of("merchant", name), name, "merchant", SHOP_TAG).body();
    }

    /** True if {@code clicked} is a merchant. */
    public boolean isMerchant(Entity clicked) {
        return clicked.getScoreboardTags().contains(SHOP_TAG);
    }

    /** A standing NPC's body. */
    private record Figure(Mannequin body) {
        boolean valid() {
            return body.isValid();
        }
    }

    /**
     * Spawns an NPC body: a mannequin wearing {@code look}'s pack skin and tools, named, with a
     * status line under the name, unhurt by anything and impossible to shove around. It carries
     * {@code roleTag} so clicks can be routed.
     */
    private Figure spawnFigure(Location location, NpcLook look, String name, String status, String roleTag) {
        Mannequin body = location.getWorld().spawn(location, Mannequin.class, m -> {
            Mannequins.skin(m, look.skin(), look.slim());
            m.customName(Component.text(name));
            m.setCustomNameVisible(true);
            m.setDescription(Component.text(status, NamedTextColor.GRAY));
            m.setImmovable(true);
            m.setInvulnerable(true);
            m.setCollidable(false);
            m.setSilent(true);
            m.setRemoveWhenFarAway(false);
            hold(m.getEquipment(), look);
            m.addScoreboardTag(NPC_TAG);
            m.addScoreboardTag(roleTag);
        });
        bodies.add(body);
        return new Figure(body);
    }

    private static void hold(EntityEquipment gear, NpcLook look) {
        if (gear == null) {
            return;
        }
        Material main = look.mainHand() == null ? null : Material.matchMaterial(look.mainHand());
        Material off = look.offHand() == null ? null : Material.matchMaterial(look.offHand());
        if (main != null) {
            gear.setItemInMainHand(new ItemStack(main));
        }
        if (off != null) {
            gear.setItemInOffHand(new ItemStack(off));
        }
        if (look.hat() != null) {
            // Anything in the head slot is drawn on the head, and the model's own geometry sets its size and shape.
            gear.setHelmet(Mannequins.model(look.hat()));
        }
    }

    /** The village the NPCs live in (identities, relationships, routines). */
    public Village village() {
        return village;
    }

    /**
     * Re-plans every resident: works out where its routine wants it this hour, shows what it is doing
     * under its name, and sets where {@link #tickMotion} should walk it. NPCs someone is talking to
     * hold still ({@code engaged}).
     */
    public void tickRoutines(java.util.function.Predicate<UUID> engaged) {
        residents.values().removeIf(r -> !r.figure.valid());
        for (Resident r : residents.values()) {
            World world = r.figure.body().getWorld();
            if (r.prey != null) {
                if (r.prey.isValid() && !r.prey.isDead() && r.prey.getWorld() == world) {
                    Point to = toPoint(r.prey.getLocation());
                    setStatus(r, "fighting");
                    r.goal = to;
                    r.path.clear();
                    r.path.addAll(r.way == null || distance(r.at, to) < 6 ? List.of(to) : r.way.apply(r.at, to));
                    r.walkTo = r.path.poll();
                    continue;
                }
                r.prey = null;
                r.goal = null;
            }
            int hour = Routines.hourFromDaytimeTicks(world.getTime());
            TimeBlock block = village.routine(r.identityId).activityAt(hour);
            Point target = r.anchors.resolve(block.place(), r.gather != null ? Optional.of(r.gather) : tavernIn(world));
            boolean arrived = Walker.arrived(r.at, target);
            boolean busy = engaged.test(r.identityId);
            setStatus(r, busy ? "chatting" : arrived ? block.activity().label() : "on the way");
            if (arrived || busy) {
                r.walkTo = null;
                r.goal = null;
            } else if (!target.equals(r.goal)) {
                r.goal = target;
                r.path.clear();
                r.path.addAll(r.way == null ? List.of(target) : r.way.apply(r.at, target));
                r.walkTo = r.path.poll();
            }
        }
    }

    /**
     * Runs every tick: walks each resident with somewhere to be a small step toward it, facing where
     * it's going (small per-tick moves make the client play the walk cycle), and every few ticks
     * turns NPCs that are standing still to look at the nearest player in range.
     */
    public void tickMotion() {
        tick++;
        for (Resident r : residents.values()) {
            Point target = r.walkTo;
            if (target == null || !r.figure.valid()) {
                continue;
            }
            World world = r.figure.body().getWorld();
            if (r.prey != null && strike(r)) {
                continue;
            }
            // Corners are rounded exactly, or walkers would clip the buildings on them.
            if (r.path.isEmpty() ? Walker.arrived(r.at, target) : Math.hypot(target.x() - r.at.x(), target.z() - r.at.z()) < 0.05) {
                r.walkTo = r.path.poll();
                continue;
            }
            Point next = Walker.step(r.at, target, r.prey != null ? RUN_SPEED : WALK_SPEED);
            if (!world.isChunkLoaded((int) Math.floor(next.x()) >> 4, (int) Math.floor(next.z()) >> 4)) {
                continue;
            }
            openDoor(world, next);
            double y = groundY(world, next);
            float yaw = (float) Math.toDegrees(Math.atan2(-(next.x() - r.at.x()), next.z() - r.at.z()));
            r.at = new Point(next.x(), y, next.z());
            r.figure.body().teleport(new Location(world, next.x(), y, next.z(), yaw, 0f));
        }
        if (tick % LOOK_PERIOD != 0) {
            return;
        }
        openDoors.entrySet().removeIf(e -> {
            if (tick < e.getValue()) {
                return false;
            }
            swing(e.getKey(), false);
            return true;
        });
        bodies.removeIf(b -> !b.isValid());
        for (Mannequin body : bodies) {
            if (isWalking(body)) {
                continue;
            }
            Player nearest = nearestPlayer(body.getLocation());
            if (nearest != null) {
                body.lookAt(nearest.getEyeLocation(), LookAnchor.EYES);
            }
        }
    }

    /** Sends a guard after a monster, unless they're already fighting one. */
    public void defend(UUID identityId, LivingEntity monster) {
        Resident r = residents.get(identityId);
        if (r != null && r.prey == null) {
            r.prey = monster;
        }
    }

    /** True if the guard is close enough to fight, which they then do. */
    private boolean strike(Resident r) {
        Location prey = r.prey.getLocation();
        if (!r.prey.isValid() || distance(r.at, toPoint(prey)) > REACH + r.prey.getWidth() / 2 || Math.abs(prey.getY() - r.at.y()) > 3) {
            return false;
        }
        Mannequin body = r.figure.body();
        body.lookAt(r.prey.getEyeLocation(), LookAnchor.EYES);
        if (tick >= r.nextBlow) {
            r.nextBlow = tick + BLOW_PERIOD;
            body.swingMainHand();
            body.getWorld().playSound(body.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8f, 1f);
            // A share of its health, so guards stay a match for the monsters around their city.
            r.prey.damage(5 + r.prey.getAttribute(Attribute.MAX_HEALTH).getValue() * 0.15, body);
        }
        return true;
    }

    private static double distance(Point a, Point b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    /** Opens a closed door someone is about to walk through, and remembers to close it behind them. */
    private void openDoor(World world, Point at) {
        Block block = world.getBlockAt((int) Math.floor(at.x()), (int) Math.floor(at.y() + 0.1), (int) Math.floor(at.z()));
        if (!(block.getBlockData() instanceof Door door) || door.isOpen() && !openDoors.containsKey(block)) {
            return;
        }
        if (!door.isOpen()) {
            swing(block, true);
        }
        openDoors.put(block, tick + 20);
    }

    private static void swing(Block lower, boolean open) {
        for (Block half : new Block[] {lower, lower.getRelative(BlockFace.UP)}) {
            if (half.getBlockData() instanceof Door door) {
                door.setOpen(open);
                half.setBlockData(door, false);
            }
        }
        lower.getWorld().playSound(lower.getLocation(), open ? Sound.BLOCK_WOODEN_DOOR_OPEN : Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.6f, 1f);
    }

    private boolean isWalking(Mannequin body) {
        UUID id = talkerIdentity.get(body.getUniqueId());
        Resident r = id == null ? null : residents.get(id);
        return r != null && r.walkTo != null;
    }

    private static Player nearestPlayer(Location at) {
        Player best = null;
        double bestD = LOOK_RADIUS * LOOK_RADIUS;
        for (Player p : at.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(at);
            if (d <= bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    private void setStatus(Resident r, String status) {
        if (status.equals(r.shownStatus)) {
            return;
        }
        r.shownStatus = status;
        r.figure.body().setDescription(Component.text(status, NamedTextColor.GRAY));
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
