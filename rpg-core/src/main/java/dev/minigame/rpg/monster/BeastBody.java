package dev.minigame.rpg.monster;

import dev.minigame.rpg.npc.Mannequins;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mob;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A beast of several 3D models, one per limb, riding on its mob so that they move as smoothly as it
 * does. Every other tick each limb is told its next pose, and the client fills in the movement.
 */
final class BeastBody implements Body {

    private static final int STEP = 2;
    private static final int FALL = 12;

    private final Plugin plugin;
    private final Skeleton skeleton;
    private final MonsterKind kind;
    private final float scale;
    private final List<ItemDisplay> limbs = new ArrayList<>();
    private Location last;
    private int age;
    private float stride;
    private float pace;
    private float strike;
    private int flash;
    private float yaw;

    BeastBody(MonsterKind kind, Mob mob, Plugin plugin, String tag) {
        this.plugin = plugin;
        this.kind = kind;
        this.skeleton = Skeleton.of(kind.body());
        this.scale = (float) kind.scale();
        this.last = mob.getLocation();
        for (Skeleton.Limb limb : skeleton.limbs()) {
            ItemDisplay d = mob.getWorld().spawn(mob.getLocation(), ItemDisplay.class, e -> {
                e.setItemStack(Mannequins.model("grassrpg:beast/" + limb.model()));
                e.setPersistent(false);
                e.setInterpolationDuration(STEP);
                e.addScoreboardTag(tag);
                if (limb.part() == Skeleton.Part.BODY) {
                    e.setShadowRadius(0.5f * scale);
                }
            });
            mob.addPassenger(d);
            limbs.add(d);
        }
    }

    @Override
    public void tick(Mob mob) {
        Location now = mob.getLocation();
        double moved = now.getWorld() == last.getWorld() ? Math.hypot(now.getX() - last.getX(), now.getZ() - last.getZ()) : 0;
        last = now;
        pace += ((float) Math.min(1, moved / 0.18) - pace) * 0.3f;
        stride += (float) Math.min(1.2, moved * 4 / scale);
        strike = Math.max(0, strike - 0.1f);
        if (flash > 0 && --flash == 0) {
            limbs.forEach(d -> d.setBrightness(null));
        }
        if (age++ % STEP == 0) {
            yaw = mob.getBodyYaw();
            pose(limbs.isEmpty() ? 0 : (float) (limbs.get(0).getLocation().getY() - now.getY()), new Quaternionf(), STEP);
        }
    }

    /**
     * @param lift how far above the beast's feet the displays themselves are
     * @param fall turns the whole beast about its feet
     */
    private void pose(float lift, Quaternionf fall, int ticks) {
        Quaternionf heading = new Quaternionf().rotateY((float) Math.toRadians(-yaw)).mul(fall);
        for (int i = 0; i < limbs.size(); i++) {
            Skeleton.Pose p = Skeleton.pose(skeleton.limbs().get(i), stride, pace, strike, age / 20f);
            ItemDisplay d = limbs.get(i);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(new Transformation(heading.transform(p.at().mul(scale), new Vector3f()).sub(0, lift, 0),
                    new Quaternionf(heading).mul(p.turn()), new Vector3f(scale), new Quaternionf()));
        }
    }

    @Override
    public void attack() {
        strike = 1;
    }

    @Override
    public void hurt() {
        flash = 3;
        cry(Voices.hurt(kind));
        limbs.forEach(d -> d.setBrightness(new Display.Brightness(15, 15)));
    }

    private void cry(Sound what) {
        if (what != null) {
            last.getWorld().playSound(last, what, 1f, 0.8f);
        }
    }

    @Override
    public void die() {
        cry(Voices.death(kind));
        for (ItemDisplay d : limbs) {
            d.leaveVehicle();
            d.teleport(new Location(last.getWorld(), last.getX(), last.getY(), last.getZ()));
        }
        pace = 0;
        pose(0, new Quaternionf(), 0);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> pose(0.1f * scale, new Quaternionf().rotateZ((float) Math.PI / 2), FALL), 2);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            last.getWorld().spawnParticle(Particle.POOF, last, (int) (12 * scale), 0.4 * scale, 0.3, 0.4 * scale, 0.03);
            remove();
        }, 2 + FALL + 14);
    }

    @Override
    public void remove() {
        limbs.forEach(ItemDisplay::remove);
    }
}
