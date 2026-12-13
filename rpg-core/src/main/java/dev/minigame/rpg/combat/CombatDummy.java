package dev.minigame.rpg.combat;

import dev.minigame.rpg.anim.AnimatedRig;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

import java.util.Random;

/**
 * A training dummy that adapts to whoever fights it. The player attacks the dummy's {@link Interaction}
 * hitbox; each new attack (detected by polling {@link Interaction#getLastAttack()}) deals skill-based
 * damage, awards melee XP, and may be dodged or softened according to the dummy's current difficulty.
 * When the dummy is beaten, how quickly it fell feeds {@link AdaptiveDifficulty}, so the next round is
 * tuned to the fighter: a beginner keeps getting a gentle target, an expert a punishing one.
 */
public final class CombatDummy {

    public static final String MELEE_SKILL = "melee";

    private static final double BASE_MAX_HEALTH = 100.0;
    private static final double PAR_KILL_SECONDS = 15.0; // beat it faster than this → difficulty rises
    private static final long XP_PER_HIT = 3L;

    private final AnimatedRig rig;
    private final Interaction hitbox;
    private final AdaptiveDifficulty difficulty = new AdaptiveDifficulty();

    private double maxHealth;
    private double health;
    private long lastAttackTimestamp;
    private long fightStartMillis;
    private boolean fighting;

    public CombatDummy(AnimatedRig rig, Interaction hitbox) {
        this.rig = rig;
        this.hitbox = hitbox;
        resetHealth();
    }

    private void resetHealth() {
        maxHealth = BASE_MAX_HEALTH * difficulty.healthMultiplier();
        health = maxHealth;
        fighting = false;
    }

    public boolean isValid() {
        return hitbox.isValid() && rig.display().isValid();
    }

    public void remove() {
        if (hitbox.isValid()) {
            hitbox.remove();
        }
        if (rig.display().isValid()) {
            rig.display().remove();
        }
    }

    /** Advances the idle animation and processes any new attack on the hitbox. */
    public void tick(double dtSeconds, ProfileService profiles, XpCurve curve, Random rng) {
        rig.advance(dtSeconds);

        Interaction.PreviousInteraction attack = hitbox.getLastAttack();
        if (attack == null || attack.getTimestamp() <= lastAttackTimestamp) {
            return;
        }
        lastAttackTimestamp = attack.getTimestamp();

        OfflinePlayer off = attack.getPlayer();
        if (off == null) {
            return;
        }
        Player player = off.getPlayer();
        if (player == null) {
            return; // attacker left
        }
        strike(player, profiles, curve, rng);
    }

    private void strike(Player player, ProfileService profiles, XpCurve curve, Random rng) {
        if (!fighting) {
            fighting = true;
            fightStartMillis = System.currentTimeMillis();
        }

        if (rng.nextDouble() < difficulty.dodgeChance()) {
            player.sendActionBar(net.kyori.adventure.text.Component.text("The dummy dodged!"));
            return;
        }

        PlayerProfile profile = profiles.get(player.getUniqueId())
                .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
        int meleeLevel = profile.skills().get(MELEE_SKILL).level(curve);
        double weaponBase = Weapons.baseDamage(player.getInventory().getItemInMainHand().getType());

        double dealt = DamageCalculator.baseDamage(meleeLevel, weaponBase) * (1.0 - difficulty.mitigation());
        health -= dealt;

        LevelUp up = profile.skills().addXp(MELEE_SKILL, XP_PER_HIT, curve);

        if (health <= 0.0) {
            defeat(player);
        } else {
            player.sendRichMessage("<red>Dummy <white>" + Math.round(health) + "/" + Math.round(maxHealth)
                    + " <dark_gray>| diff " + Math.round(difficulty.difficulty() * 100) + "%");
        }
        if (up.leveledUp()) {
            player.sendRichMessage("<gold>Melee leveled up to <yellow>" + up.toLevel() + "<gold>!");
        }
    }

    private void defeat(Player player) {
        double seconds = Math.max(0.001, (System.currentTimeMillis() - fightStartMillis) / 1000.0);
        double performance = Math.max(0.0, Math.min(1.0, PAR_KILL_SECONDS / seconds));
        difficulty.record(performance);
        player.sendRichMessage("<green>Dummy defeated in <white>" + String.format(java.util.Locale.ROOT, "%.1f", seconds)
                + "s<green>! It adapts — difficulty now <yellow>" + Math.round(difficulty.difficulty() * 100) + "%<green>.");
        resetHealth(); // uses the new difficulty
    }
}
