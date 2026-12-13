package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.SkillProgress;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The {@code /rpg} command — the spine's in-game window onto profiles, currency and skills:
 * <ul>
 *   <li>{@code /rpg balance} — your purse</li>
 *   <li>{@code /rpg pay <player> <amount>} — send coins to another online player</li>
 *   <li>{@code /rpg skills} — your skills and levels</li>
 *   <li>{@code /rpg give <amount>} and {@code /rpg addxp <skill> <amount>} — admin/testing (rpg.admin)</li>
 * </ul>
 * Amounts use the coin syntax, e.g. {@code 1g 20s 5c}.
 */
public final class RpgCommand implements CommandExecutor, TabCompleter {

    private final Plugin plugin;
    private final ProfileService profiles;
    private final XpCurve curve;

    public RpgCommand(Plugin plugin, ProfileService profiles, XpCurve curve) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.curve = curve;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "balance" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "balance", "bal" -> balance(sender);
            case "pay" -> pay(sender, args);
            case "skills", "skill" -> skills(sender);
            case "give" -> give(sender, args);
            case "addxp" -> addXp(sender, args);
            default -> help(sender);
        }
        return true;
    }

    private void balance(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have a purse.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        sender.sendRichMessage("<gold>Purse: <yellow>" + profile.purse().balance());
    }

    private void pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can pay.");
            return;
        }
        if (args.length < 3) {
            sender.sendRichMessage("<red>Usage: /rpg pay <player> <amount>  (e.g. /rpg pay Ada 1g 20s)");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendRichMessage("<red>" + args[1] + " isn't online.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            sender.sendRichMessage("<red>You can't pay yourself.");
            return;
        }
        Money amount = parseAmount(sender, joinFrom(args, 2));
        if (amount == null) {
            return;
        }
        if (amount.isZero()) {
            sender.sendRichMessage("<red>Amount must be more than zero.");
            return;
        }
        PlayerProfile from = profileOf(player);
        PlayerProfile to = profileOf(target);
        try {
            from.purse().withdraw(amount);
        } catch (InsufficientFundsException e) {
            sender.sendRichMessage("<red>Not enough coins. You have <yellow>" + e.available() + "<red>.");
            return;
        }
        to.purse().deposit(amount);
        sender.sendRichMessage("<green>Paid <yellow>" + amount + " <green>to <white>" + target.getName() + "<green>.");
        target.sendRichMessage("<green>You received <yellow>" + amount + " <green>from <white>" + player.getName() + "<green>.");
    }

    private void skills(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have skills.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        Map<String, SkillProgress> all = profile.skills().view();
        if (all.isEmpty()) {
            sender.sendRichMessage("<gray>You haven't trained any skills yet.");
            return;
        }
        sender.sendRichMessage("<gold>Skills:");
        all.forEach((id, progress) -> {
            int level = progress.level(curve);
            long into = progress.xpIntoLevel(curve);
            long span = progress.xpForNextLevel(curve);
            String tail = span > 0 ? " <dark_gray>(" + into + "/" + span + " xp)" : " <dark_gray>(max)";
            sender.sendRichMessage("<gray> • <white>" + id + " <yellow>lvl " + level + tail);
        });
    }

    private void give(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<red>You don't have permission.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can receive coins this way.");
            return;
        }
        if (args.length < 2) {
            sender.sendRichMessage("<red>Usage: /rpg give <amount>");
            return;
        }
        Money amount = parseAmount(sender, joinFrom(args, 1));
        if (amount == null) {
            return;
        }
        profileOf(player).purse().deposit(amount);
        sender.sendRichMessage("<green>Added <yellow>" + amount + "<green>. New balance: <yellow>"
                + profileOf(player).purse().balance());
    }

    private void addXp(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<red>You don't have permission.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have skills.");
            return;
        }
        if (args.length < 3) {
            sender.sendRichMessage("<red>Usage: /rpg addxp <skill> <amount>");
            return;
        }
        long xp;
        try {
            xp = Long.parseLong(args[2]);
        } catch (NumberFormatException e) {
            sender.sendRichMessage("<red>Amount must be a whole number.");
            return;
        }
        LevelUp result = profileOf(player).skills().addXp(args[1].toLowerCase(Locale.ROOT), xp, curve);
        if (result.leveledUp()) {
            sender.sendRichMessage("<gold>" + args[1] + " leveled up to <yellow>" + result.toLevel() + "<gold>!");
        } else {
            sender.sendRichMessage("<gray>" + args[1] + " is level " + result.toLevel() + ".");
        }
    }

    private void help(CommandSender sender) {
        sender.sendRichMessage("<gold>GrassRPG <gray>— <white>/rpg balance<gray>, <white>pay <player> <amount><gray>, <white>skills");
        if (sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<dark_gray>admin: /rpg give <amount>, /rpg addxp <skill> <amount>");
        }
    }

    // ------------------------------------------------------------------ helpers

    private PlayerProfile profileOf(Player player) {
        // Normally loaded on join; fall back to a synchronous load if the command beats that task.
        return profiles.get(player.getUniqueId())
                .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
    }

    private Money parseAmount(CommandSender sender, String text) {
        try {
            Money amount = Money.parse(text);
            if (amount.isNegative()) {
                sender.sendRichMessage("<red>Amount can't be negative.");
                return null;
            }
            return amount;
        } catch (IllegalArgumentException e) {
            sender.sendRichMessage("<red>Not a valid amount: <white>" + text + "<red>. Try <white>1g 20s 5c<red>.");
            return null;
        }
    }

    private static String joinFrom(String[] args, int start) {
        return String.join(" ", java.util.Arrays.copyOfRange(args, start, args.length));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("balance", "pay", "skills"));
            if (sender.hasPermission("rpg.admin")) {
                subs.add("give");
                subs.add("addxp");
            }
            return prefix(subs, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("pay")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return prefix(names, args[1]);
        }
        return List.of();
    }

    private static List<String> prefix(List<String> options, String typed) {
        String t = typed.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(t)) {
                out.add(o);
            }
        }
        return out;
    }
}
