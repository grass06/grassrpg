package dev.minigame.rpg.plugin;

import dev.minigame.rpg.combat.CombatClass;
import dev.minigame.rpg.combat.CombatStyle;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.XpCurve;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** What the fighting parts of the plugin need to know about a player. */
final class Fighter {

    private final ProfileService profiles;
    private final XpCurve curve;

    private GuildCommand guilds;

    Fighter(ProfileService profiles, XpCurve curve) {
        this.profiles = profiles;
        this.curve = curve;
    }

    void setGuilds(GuildCommand guilds) {
        this.guilds = guilds;
    }

    /** What a player learns from a monster worth this much, their guild's bonus included. */
    long fromMonster(Player p, long xp) {
        return guilds == null || xp <= 0 ? xp : guilds.withBonus(p, xp);
    }

    PlayerProfile profile(Player p) {
        return profiles.get(p.getUniqueId()).orElseGet(() -> profiles.load(p.getUniqueId(), p.getName()));
    }

    /** The player's combat job, or null. */
    CombatClass job(Player p) {
        return CombatClass.of(profile(p).combatJobId()).orElse(null);
    }

    int level(Player p, String skill) {
        return profile(p).skills().get(skill).level(curve);
    }

    int level(Player p, CombatStyle style) {
        return level(p, CombatClass.skillFor(job(p), style));
    }

    /** The level of the player's best way of fighting. */
    int best(Player p) {
        int best = 1;
        for (CombatStyle s : CombatStyle.values()) {
            best = Math.max(best, level(p, s.skillId()));
        }
        for (CombatClass c : CombatClass.values()) {
            best = Math.max(best, level(p, c.job().skillId()));
        }
        return best;
    }

    /** The skill their job trains, or melee without one. */
    String mainSkill(Player p) {
        CombatClass job = job(p);
        return job == null ? CombatStyle.MELEE.skillId() : job.job().skillId();
    }

    void train(Player p, String skill, long xp) {
        if (xp <= 0) {
            return;
        }
        if (guilds != null) {
            guilds.learned(p, xp);
        }
        LevelUp up = profile(p).skills().addXp(skill, xp, curve);
        if (up.leveledUp()) {
            p.sendRichMessage("<gold>Your " + skill + " is now level <yellow>" + up.toLevel() + "<gold>!");
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        }
    }

    static void hint(Player p, String text, NamedTextColor colour) {
        p.sendActionBar(Component.text(text, colour));
    }
}
