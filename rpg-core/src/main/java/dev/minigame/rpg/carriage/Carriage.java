package dev.minigame.rpg.carriage;

import dev.minigame.rpg.npc.Mannequins;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

/**
 * A carriage in the world. What's saved is one interaction entity that knows whose it is, which kind,
 * and what's in the trunk; it's also what players click. The models, horses and seats are only there
 * while someone is near, and are made anew from it.
 */
final class Carriage implements InventoryHolder {

    static final String TAG = "grassrpg.carriage";
    static final NamespacedKey KIND = new NamespacedKey("grassrpg", "carriage_kind");
    private static final NamespacedKey OWNER = new NamespacedKey("grassrpg", "carriage_owner");
    private static final NamespacedKey OWNER_NAME = new NamespacedKey("grassrpg", "carriage_owner_name");
    private static final NamespacedKey YAW = new NamespacedKey("grassrpg", "carriage_yaw");
    private static final NamespacedKey CARGO = new NamespacedKey("grassrpg", "carriage_cargo");

    /** Ticks the client takes to glide to each new place; the same as it gives living things. */
    private static final int GLIDE = 3;
    /** The displays are this far off the ground, so that they're lit by the air and not by the road. */
    private static final float LIFT = 1;
    private static final float MODEL_MIDDLE = 1.5f;
    private static final float WIDTH = 2.2f;
    /** Low enough with people aboard that they look over it, and don't click it all the time. */
    private static final float HEIGHT_RIDDEN = 1.2f;
    private static final Horse.Color[] COATS = Horse.Color.values();

    private final Interaction anchor;
    private final CarriageKind kind;
    private final UUID owner;
    private final String ownerName;
    private final Drive drive;
    private final Ground ground;
    private final Inventory cargo;
    private final List<ItemDisplay> seats = new ArrayList<>();
    private final List<ItemDisplay> models = new ArrayList<>();
    private final List<ItemDisplay> wheels = new ArrayList<>();
    private final List<Horse> horses = new ArrayList<>();
    private int age;
    private double sinceStep;
    private int sinceRefusal = 100;
    private boolean ridden;

    private Carriage(Interaction anchor, CarriageKind kind, UUID owner, String ownerName, float yaw) {
        this.anchor = anchor;
        this.kind = kind;
        this.owner = owner;
        this.ownerName = ownerName;
        Location at = anchor.getLocation();
        this.drive = new Drive(kind, at.getX(), at.getY(), at.getZ(), yaw);
        this.ground = new Roads(at.getWorld());
        this.cargo = Bukkit.createInventory(this, kind.cargoRows() * 9, Component.text(ownerName + "'s " + kind.displayName()));
    }

    /** The carriage this entity stands for, or null if it's something else. */
    static Carriage of(Entity e) {
        if (!(e instanceof Interaction anchor)) {
            return null;
        }
        PersistentDataContainer data = e.getPersistentDataContainer();
        String kind = data.get(KIND, PersistentDataType.STRING);
        String owner = data.get(OWNER, PersistentDataType.STRING);
        if (kind == null || owner == null) {
            return null;
        }
        try {
            Carriage c = new Carriage(anchor, CarriageKind.valueOf(kind), UUID.fromString(owner),
                    data.getOrDefault(OWNER_NAME, PersistentDataType.STRING, "Someone"), data.getOrDefault(YAW, PersistentDataType.FLOAT, 0f));
            byte[] cargo = data.get(CARGO, PersistentDataType.BYTE_ARRAY);
            if (cargo != null) {
                c.cargo.setContents(ItemStack.deserializeItemsFromBytes(cargo));
            }
            return c;
        } catch (RuntimeException broken) {
            // Left as it is, so that whatever is in it can still be rescued.
            Bukkit.getLogger().log(Level.SEVERE, "Could not read the carriage at " + e.getLocation(), broken);
            return null;
        }
    }

    /** Puts a new one down, or returns null if it doesn't fit there. */
    static Carriage place(CarriageKind kind, Player owner, Location at) {
        Drive trial = new Drive(kind, at.getX(), at.getY(), at.getZ(), at.getYaw());
        if (!trial.settle(new Roads(at.getWorld()))) {
            return null;
        }
        Location flat = new Location(at.getWorld(), at.getX(), trial.y(), at.getZ());
        Interaction anchor = at.getWorld().spawn(flat, Interaction.class, e -> {
            e.setPersistent(true);
            e.setResponsive(true);
            e.addScoreboardTag(TAG);
            PersistentDataContainer data = e.getPersistentDataContainer();
            data.set(KIND, PersistentDataType.STRING, kind.name());
            data.set(OWNER, PersistentDataType.STRING, owner.getUniqueId().toString());
            data.set(OWNER_NAME, PersistentDataType.STRING, owner.getName());
            data.set(YAW, PersistentDataType.FLOAT, at.getYaw());
        });
        return of(anchor);
    }

    UUID id() {
        return anchor.getUniqueId();
    }

    Interaction anchor() {
        return anchor;
    }

    CarriageKind kind() {
        return kind;
    }

    boolean ownedBy(Player p) {
        return owner.equals(p.getUniqueId());
    }

    String ownerName() {
        return ownerName;
    }

    Location location() {
        return new Location(anchor.getWorld(), drive.x(), drive.y(), drive.z(), (float) drive.yaw(), 0);
    }

    // ------------------------------------------------------------- appearing and disappearing

    boolean awake() {
        return !seats.isEmpty();
    }

    /** True if all of it is still there. */
    boolean whole() {
        return parts().stream().allMatch(Entity::isValid);
    }

    private List<Entity> parts() {
        List<Entity> all = new ArrayList<>(seats);
        all.addAll(models);
        all.addAll(wheels);
        all.addAll(horses);
        return all;
    }

    boolean owns(Entity e) {
        return e.equals(anchor) || e instanceof Horse h && horses.contains(h);
    }

    /** True once the land it stands on is all there to be stood on. */
    boolean canWake() {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!anchor.getWorld().isChunkLoaded((int) Math.floor(drive.x() + dx * 5) >> 4, (int) Math.floor(drive.z() + dz * 5) >> 4)) {
                    return false;
                }
            }
        }
        return true;
    }

    void wake() {
        drive.settle(ground);
        for (int i = 0; i < kind.seats().size(); i++) {
            seats.add(display(null, seatAt(i)));
        }
        models.add(display(kind.model() + "_body", bodyAt()));
        models.add(display(kind.model() + "_pole", bodyAt()));
        for (CarriageKind.Wheel w : kind.wheels()) {
            wheels.add(display(w.model(), bodyAt()));
        }
        for (int i = 0; i < kind.team().size(); i++) {
            horses.add(anchor.getWorld().spawn(horseAt(i), Horse.class, this::harness));
        }
        shape(models.get(0), 0, MODEL_MIDDLE, 0, 0);
        shape(models.get(1), 0, MODEL_MIDDLE, kind.poleAt(), 0);
        turnWheels();
        resize();
    }

    private ItemDisplay display(String model, Location at) {
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            if (model != null) {
                e.setItemStack(Mannequins.model("grassrpg:carriage/" + model));
            }
            e.setPersistent(false);
            e.setTeleportDuration(GLIDE);
            e.setInterpolationDuration(GLIDE);
            e.addScoreboardTag(TAG);
        });
    }

    private void harness(Horse h) {
        h.setPersistent(false);
        h.addScoreboardTag(TAG);
        h.setAdult();
        h.setTamed(true);
        h.setAI(false);
        h.setGravity(false);
        h.setInvulnerable(true);
        h.setCollidable(false);
        h.setSilent(true);
        h.setColor(COATS[Math.floorMod(id().hashCode(), COATS.length)]);
        h.setStyle(Horse.Style.NONE);
        ItemStack harness = new ItemStack(Material.LEATHER_HORSE_ARMOR);
        LeatherArmorMeta meta = (LeatherArmorMeta) harness.getItemMeta();
        meta.setColor(kind == CarriageKind.COACH ? Color.fromRGB(70, 24, 30) : Color.fromRGB(84, 56, 36));
        harness.setItemMeta(meta);
        h.getEquipment().setItem(EquipmentSlot.BODY, harness);
    }

    /** Takes everything but the anchor away, letting riders off first. */
    void sleep() {
        for (Player p : riders()) {
            p.leaveVehicle();
            p.teleport(beside(p));
        }
        parts().forEach(Entity::remove);
        seats.clear();
        models.clear();
        wheels.clear();
        horses.clear();
        ridden = false;
    }

    // ------------------------------------------------------------- where everything goes

    private Location bodyAt() {
        return new Location(anchor.getWorld(), drive.x(), drive.y() + LIFT, drive.z(), (float) drive.yaw(), (float) drive.pitch());
    }

    private Location horseAt(int i) {
        double side = kind.team().get(i).x();
        double yaw = Math.toRadians(drive.teamYaw());
        double x = drive.teamX() + side * Math.cos(yaw);
        double z = drive.teamZ() + side * Math.sin(yaw);
        double y = ground.height(x, z, drive.teamY());
        return new Location(anchor.getWorld(), x, Double.isNaN(y) ? drive.teamY() : y, z, (float) drive.teamYaw(), 0);
    }

    private Location seatAt(int i) {
        CarriageKind.Place p = kind.seats().get(i);
        Vector3d v = new Vector3d(p.x(), p.y() - LIFT, p.z()).rotateX(Math.toRadians(drive.pitch())).rotateY(Math.toRadians(-drive.yaw()));
        return new Location(anchor.getWorld(), drive.x() + v.x, drive.y() + LIFT + v.y, drive.z() + v.z, (float) drive.yaw(), 0);
    }

    private static void shape(ItemDisplay d, double x, double y, double z, double spin) {
        d.setInterpolationDelay(0);
        d.setTransformation(new Transformation(new Vector3f((float) x, (float) y - LIFT, (float) z),
                new Quaternionf().rotateX((float) (spin % (2 * Math.PI))), new Vector3f(1), new Quaternionf()));
    }

    private void turnWheels() {
        for (int i = 0; i < wheels.size(); i++) {
            CarriageKind.Wheel w = kind.wheels().get(i);
            shape(wheels.get(i), w.x(), w.radius(), w.z(), drive.travelled() / w.radius());
        }
    }

    private void moveAll() {
        Location body = bodyAt();
        Location feet = location();
        feet.setYaw(0);
        anchor.teleport(feet);
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).teleport(seatAt(i));
        }
        models.forEach(d -> d.teleport(body));
        wheels.forEach(d -> d.teleport(body));
        for (int i = 0; i < horses.size(); i++) {
            horses.get(i).teleport(horseAt(i));
        }
        if (age % 2 == 0) {
            turnWheels();
        }
    }

    // ------------------------------------------------------------- driving

    /** One tick, while awake. */
    void tick() {
        age++;
        Player driver = null;
        for (Entity e : seats.get(0).getPassengers()) {
            driver = e instanceof Player p ? p : driver;
        }
        if (age % 5 == 0 && ridden == riders().isEmpty()) {
            resize();
        }
        int ahead = 0;
        int steer = 0;
        boolean gallop = false;
        if (driver != null) {
            var keys = driver.getCurrentInput();
            ahead = (keys.isForward() ? 1 : 0) - (keys.isBackward() ? 1 : 0);
            steer = (keys.isRight() ? 1 : 0) - (keys.isLeft() ? 1 : 0);
            gallop = keys.isSprint();
        }
        sinceRefusal++;
        double before = drive.travelled();
        if (drive.step(ahead, steer, gallop, ground)) {
            moveAll();
            clatter(Math.abs(drive.travelled() - before));
            return;
        }
        if (drive.refused() && sinceRefusal > 40) {
            sinceRefusal = 0;
            anchor.getWorld().playSound(horses.get(0).getLocation(), Sound.ENTITY_HORSE_ANGRY, 0.8f, 1);
            if (driver != null) {
                driver.sendActionBar(Component.text("The horses won't go there. Back up with S."));
            }
        }
    }

    private void clatter(double moved) {
        sinceStep += moved;
        if (sinceStep < 1.5) {
            return;
        }
        sinceStep = 0;
        boolean fast = drive.going() > kind.speed() * 1.35;
        World w = anchor.getWorld();
        w.playSound(horses.get(0).getLocation(), fast ? Sound.ENTITY_HORSE_GALLOP : Sound.ENTITY_HORSE_STEP, 0.5f, 1);
        w.playSound(anchor.getLocation(), Sound.BLOCK_WOOD_STEP, 0.25f, 0.6f);
    }

    private void resize() {
        ridden = !riders().isEmpty();
        anchor.setInteractionWidth(WIDTH);
        anchor.setInteractionHeight(ridden ? HEIGHT_RIDDEN : (float) kind.height() - 0.3f);
    }

    // ------------------------------------------------------------- passengers

    List<Player> riders() {
        List<Player> all = new ArrayList<>();
        for (ItemDisplay seat : seats) {
            for (Entity e : seat.getPassengers()) {
                if (e instanceof Player p) {
                    all.add(p);
                }
            }
        }
        return all;
    }

    boolean carries(Player p) {
        return riders().contains(p);
    }

    boolean isSeat(Entity e) {
        return e instanceof ItemDisplay d && seats.contains(d);
    }

    /** Takes the first free seat. Only the owner gets the reins. Returns the seat, or -1. */
    int board(Player p) {
        for (int i = ownedBy(p) ? 0 : 1; i < seats.size(); i++) {
            if (seats.get(i).getPassengers().isEmpty()) {
                p.setRotation((float) drive.yaw(), 0);
                return seats.get(i).addPassenger(p) ? i : -1;
            }
        }
        return -1;
    }

    /** Somewhere to stand next to it, on whichever side there's room. */
    Location beside(Player p) {
        double yaw = Math.toRadians(drive.yaw());
        for (double along : new double[] {0.5, -1, 1.5}) {
            for (int side : new int[] {1, -1}) {
                double x = drive.x() + side * 1.7 * Math.cos(yaw) - along * Math.sin(yaw);
                double z = drive.z() + side * 1.7 * Math.sin(yaw) + along * Math.cos(yaw);
                double y = ground.height(x, z, drive.y());
                if (!Double.isNaN(y) && ground.clear(x, z, 0.3, y + 0.05, y + 1.85)) {
                    return new Location(anchor.getWorld(), x, y, z, p.getYaw(), p.getPitch());
                }
            }
        }
        // On top, but never in a ceiling: where the horses walked there is always room to stand.
        return new Location(anchor.getWorld(), drive.x(), drive.y(), drive.z(), p.getYaw(), p.getPitch());
    }

    // ------------------------------------------------------------- the trunk

    @Override
    public Inventory getInventory() {
        return cargo;
    }

    boolean empty() {
        return cargo.isEmpty() && cargo.getViewers().isEmpty();
    }

    /** Writes down which way it faces and what's in it. */
    void save() {
        PersistentDataContainer data = anchor.getPersistentDataContainer();
        data.set(YAW, PersistentDataType.FLOAT, (float) drive.yaw());
        if (cargo.isEmpty()) {
            data.remove(CARGO);
        } else {
            data.set(CARGO, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(cargo.getContents()));
        }
    }

    void closeTrunk() {
        List.copyOf(cargo.getViewers()).forEach(HumanEntity::closeInventory);
    }

    /** Shuts the trunk for anyone it has driven away from. */
    void closeTrunkFromAfar() {
        for (HumanEntity v : List.copyOf(cargo.getViewers())) {
            if (v.getWorld() != anchor.getWorld() || v.getLocation().distanceSquared(anchor.getLocation()) > 64) {
                v.closeInventory();
            }
        }
    }
}
