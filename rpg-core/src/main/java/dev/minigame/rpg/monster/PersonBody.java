package dev.minigame.rpg.monster;

import dev.minigame.rpg.npc.Mannequins;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Random;

/** A mannequin in a pack skin that goes wherever its mob goes. Blows to it are passed on to the mob. */
final class PersonBody implements Body {

    private static final int SKINS = 3;

    private final Mannequin body;
    private final MonsterKind kind;

    PersonBody(MonsterKind kind, Mob mob, NamespacedKey ownerKey, String tag) {
        this.kind = kind;
        Random r = new Random(mob.getUniqueId().getLeastSignificantBits());
        body = mob.getWorld().spawn(mob.getLocation(), Mannequin.class, m -> {
            String skin = kind.isBoss() ? kind.body() : kind.body() + "_" + r.nextInt(SKINS);
            Mannequins.skin(m, "grassrpg:entity/monster/" + skin, false);
            m.setDescription(Component.empty());
            m.setImmovable(true);
            m.setCollidable(false);
            m.setSilent(true);
            m.setPersistent(false);
            m.setGravity(false);
            var scale = m.getAttribute(Attribute.SCALE);
            if (scale != null) {
                scale.setBaseValue(kind.scale());
            }
            if (kind.hat() != null) {
                m.getEquipment().setHelmet(Mannequins.model("grassrpg:hat/" + kind.hat()));
            }
            if (kind.weapon() != null) {
                Material item = Material.getMaterial(kind.weapon());
                m.getEquipment().setItemInMainHand(item != null ? new ItemStack(item)
                        : Mannequins.model("grassrpg:weapon/" + kind.weapon()));
            }
            m.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, mob.getUniqueId().toString());
            m.addScoreboardTag(tag);
        });
    }

    @Override
    public void tick(Mob mob) {
        if (!body.isValid()) {
            return;
        }
        Location to = mob.getLocation();
        if (mob.getTarget() != null) {
            to.setDirection(mob.getTarget().getEyeLocation().subtract(mob.getEyeLocation()).toVector());
        }
        Location at = body.getLocation();
        if (at.distanceSquared(to) > 0.0001 || Math.abs(at.getYaw() - to.getYaw()) > 2 || Math.abs(at.getPitch() - to.getPitch()) > 2) {
            body.teleport(to);
        }
        if (!kind.caster() && mob.isHandRaised() != body.isHandRaised()) {
            if (mob.isHandRaised()) {
                body.startUsingItem(EquipmentSlot.HAND);
            } else {
                body.clearActiveItem();
            }
        }
    }

    @Override
    public void attack() {
        body.swingMainHand();
    }

    @Override
    public void hurt() {
        body.playHurtAnimation(0);
        body.getWorld().playSound(body.getLocation(), Voices.hurt(kind), 1f, 0.8f);
    }

    @Override
    public void die() {
        if (body.isValid()) {
            body.getEquipment().clear();
            body.getWorld().playSound(body.getLocation(), Voices.death(kind), 1f, 0.8f);
            body.setHealth(0);
        }
    }

    @Override
    public void remove() {
        body.remove();
    }
}
