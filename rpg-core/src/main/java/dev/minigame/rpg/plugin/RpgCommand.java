package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.combat.DummyManager;
import dev.minigame.rpg.craft.CraftResult;
import dev.minigame.rpg.craft.CraftingResolver;
import dev.minigame.rpg.craft.Ingredient;
import dev.minigame.rpg.craft.Recipe;
import dev.minigame.rpg.craft.Recipes;
import dev.minigame.rpg.gui.CraftExecutor;
import dev.minigame.rpg.gui.CraftingMenu;
import dev.minigame.rpg.reputation.ReputationService;
import dev.minigame.rpg.reputation.ReputationTier;
import dev.minigame.rpg.job.Baker;
import dev.minigame.rpg.job.Job;
import dev.minigame.rpg.job.Jobs;
import dev.minigame.rpg.npc.NpcManager;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.skill.LevelUp;
import dev.minigame.rpg.skill.SkillProgress;
import dev.minigame.rpg.skill.XpCurve;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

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
    private final NpcManager npcs;
    private final DummyManager dummies;
    private final XpCurve curve;
    private final ConversationManager conversations;
    private final ReputationService reputation;
    private final dev.minigame.rpg.gui.Shops shops;
    private final Random rng = new Random();

    public RpgCommand(Plugin plugin, ProfileService profiles, NpcManager npcs, DummyManager dummies,
                      XpCurve curve, ConversationManager conversations, ReputationService reputation,
                      dev.minigame.rpg.gui.Shops shops) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.npcs = npcs;
        this.dummies = dummies;
        this.curve = curve;
        this.conversations = conversations;
        this.reputation = reputation;
        this.shops = shops;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "balance" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "balance", "bal" -> balance(sender);
            case "pay" -> pay(sender, args);
            case "skills", "skill" -> skills(sender);
            case "rep", "reputation" -> reputation(sender);
            case "job", "jobs" -> job(sender, args);
            case "bake" -> bake(sender);
            case "craft" -> craft(sender, args);
            case "recipes" -> recipes(sender);
            case "npc" -> npc(sender, args);
            case "shop", "market" -> shop(sender);
            case "worth", "price" -> worth(sender, args);
            case "leave" -> leaveConversation(sender);
            case "dummy" -> dummy(sender, args);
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
        sender.sendRichMessage("<gold>Dignity: <yellow>" + titleCase(profile.dignity().tier().name())
                + " <dark_gray>(" + profile.dignity().score() + ")");
    }

    private void reputation(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have a reputation.");
            return;
        }
        Map<String, Integer> standings = reputation.standings(player.getUniqueId());
        if (standings.isEmpty()) {
            sender.sendRichMessage("<gray>You have no particular reputation anywhere yet.");
            return;
        }
        sender.sendRichMessage("<gold>Reputation:");
        standings.forEach((faction, score) -> {
            ReputationTier tier = ReputationTier.forScore(score);
            sender.sendRichMessage("<gray> • <white>" + faction + " <yellow>" + titleCase(tier.name())
                    + " <dark_gray>(" + score + ")");
        });
    }

    private static String titleCase(String enumName) {
        String lower = enumName.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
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

    private void job(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have jobs.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        if (args.length >= 2) {
            switch (args[1].toLowerCase(Locale.ROOT)) {
                case "list" -> {
                    sender.sendRichMessage("<gold>Jobs:");
                    for (Job j : Jobs.all()) {
                        sender.sendRichMessage("<gray> • <white>" + j.id() + " <dark_gray>— " + j.displayName()
                                + (j.production() ? " (production)" : ""));
                    }
                    return;
                }
                case "join" -> {
                    if (args.length < 3) {
                        sender.sendRichMessage("<red>Usage: /rpg job join <id>");
                        return;
                    }
                    Job job = Jobs.byId(args[2]).orElse(null);
                    if (job == null) {
                        sender.sendRichMessage("<red>No job called <white>" + args[2] + "<red>. Try /rpg job list.");
                        return;
                    }
                    profile.setJobId(job.id());
                    sender.sendRichMessage("<green>You are now a <white>" + job.displayName() + "<green>.");
                    return;
                }
                case "leave" -> {
                    profile.setJobId(null);
                    sender.sendRichMessage("<gray>You left your job.");
                    return;
                }
                default -> {
                    sender.sendRichMessage("<red>Usage: /rpg job [list|join <id>|leave]");
                    return;
                }
            }
        }
        Job current = Jobs.byId(profile.jobId()).orElse(null);
        if (current == null) {
            sender.sendRichMessage("<gray>You have no job. <white>/rpg job list<gray> to see them.");
        } else {
            int level = profile.skills().get(current.skillId()).level(curve);
            sender.sendRichMessage("<gold>Job: <white>" + current.displayName() + " <yellow>(lvl " + level + ")");
        }
    }

    private void bake(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can bake.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        Job job = Jobs.byId(profile.jobId()).orElse(null);
        if (job == null || !job.id().equals(Jobs.BAKER.id())) {
            sender.sendRichMessage("<red>You need to be a baker first: <white>/rpg job join baker");
            return;
        }
        int level = profile.skills().get(Baker.SKILL).level(curve);
        Baker.BakeResult result = Baker.bake(level);
        player.getInventory().addItem(new ItemStack(Material.BREAD, result.loaves()));
        LevelUp up = profile.skills().addXp(Baker.SKILL, result.xp(), curve);
        sender.sendRichMessage("<green>You baked <white>" + result.loaves() + " bread<green> (+"
                + result.xp() + " baking xp).");
        if (up.leveledUp()) {
            sender.sendRichMessage("<gold>Baking leveled up to <yellow>" + up.toLevel() + "<gold>!");
        }
    }

    private void recipes(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players have recipes.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        Job job = Jobs.byId(profile.jobId()).orElse(null);
        Iterable<Recipe> list = job != null ? Recipes.forSkill(job.skillId()) : Recipes.all();
        sender.sendRichMessage("<gold>Recipes" + (job != null ? " for " + job.displayName() : " (all)") + ":");
        boolean any = false;
        for (Recipe r : list) {
            any = true;
            sender.sendRichMessage("<gray> • <white>" + r.id() + " <dark_gray>(req " + r.skillId() + " "
                    + r.requiredLevel() + ") → " + r.baseOutput() + "x " + shortItem(r.outputItemId()));
        }
        if (!any) {
            sender.sendRichMessage("<gray> Take a production job first: <white>/rpg job join <id>");
        }
    }

    private void craft(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can craft.");
            return;
        }
        PlayerProfile profile = profileOf(player);
        Job job = Jobs.byId(profile.jobId()).orElse(null);
        if (args.length < 2) {
            // No recipe id: open the job's crafting GUI if they have a production job, else list in chat.
            if (job != null && job.production()) {
                new CraftingMenu(profile, curve, job.skillId()).open(player);
            } else {
                recipes(sender);
            }
            return;
        }
        Recipe recipe = Recipes.byId(args[1]).orElse(null);
        if (recipe == null) {
            sender.sendRichMessage("<red>No recipe called <white>" + args[1] + "<red>. Try /rpg recipes.");
            return;
        }
        if (job == null || !job.skillId().equals(recipe.skillId())) {
            sender.sendRichMessage("<red>Wrong job — this recipe trains <white>" + recipe.skillId()
                    + "<red>. Join the matching job with <white>/rpg job join</white>.");
            return;
        }
        CraftExecutor.craft(player, profile, recipe, curve, rng);
    }

    private static String shortItem(String itemId) {
        int colon = itemId.indexOf(':');
        return colon >= 0 ? itemId.substring(colon + 1) : itemId;
    }

    private void npc(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<red>You don't have permission.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Run this in-game where you want the NPC.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("spawn")) {
            npcs.spawnBaker(player.getLocation());
            sender.sendRichMessage("<green>Spawned a baker NPC here. Right-click it to bake.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("talker")) {
            String name = args.length >= 3 ? args[2] : "Villager";
            String role = args.length >= 4 ? joinFrom(args, 3) : "villager";
            npcs.spawnTalker(player.getLocation(), name, role);
            sender.sendRichMessage("<green>Spawned <white>" + name + "<green> (" + role
                    + "), with a family and a daily routine. Right-click to talk; say <white>bye<green> to leave.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("sethome")) {
            npcs.setHomeOfNearest(player.getLocation(), 32)
                    .ifPresentOrElse(
                            name -> sender.sendRichMessage("<green>This is now <white>" + name
                                    + "<green>'s home. They'll walk here to eat and sleep."),
                            () -> sender.sendRichMessage("<red>No talking NPC within 32 blocks."));
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("settavern")) {
            npcs.setTavern(player.getLocation());
            sender.sendRichMessage("<green>The village tavern is here. Villagers gather here from 20:00 to 22:00.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("merchant")) {
            String name = args.length >= 3 ? joinFrom(args, 2) : "Merchant";
            npcs.spawnMerchant(player.getLocation(), name);
            sender.sendRichMessage("<green>Spawned merchant <white>" + name + "<green>. Right-click to trade.");
            return;
        }
        sender.sendRichMessage("<red>Usage: /rpg npc spawn  |  /rpg npc talker [name] [role...]  |  /rpg npc merchant [name]  |  /rpg npc sethome  |  /rpg npc settavern");
    }

    /** Admin shortcut to the market screen; players trade by visiting a merchant NPC. */
    private void shop(CommandSender sender) {
        if (!sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<yellow>Find a merchant to trade — right-click one in town.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can trade.");
            return;
        }
        shops.open(player, profileOf(player), "Market");
    }

    /** {@code /rpg worth [item]}: what merchants pay for an item (default: the one in hand). */
    private void worth(CommandSender sender, String[] args) {
        org.bukkit.Material item;
        if (args.length >= 2) {
            item = org.bukkit.Material.matchMaterial(args[1]);
        } else if (sender instanceof Player player && !player.getInventory().getItemInMainHand().isEmpty()) {
            item = player.getInventory().getItemInMainHand().getType();
        } else {
            sender.sendRichMessage("<yellow>Hold an item, or use <white>/rpg worth <item><yellow>.");
            return;
        }
        var price = item == null ? java.util.Optional.<Money>empty() : shops.worth(ItemPrices.id(item));
        if (price.isEmpty()) {
            sender.sendRichMessage("<red>No such item.");
            return;
        }
        sender.sendMessage(net.kyori.adventure.text.Component.translatable(item.translationKey())
                .append(net.kyori.adventure.text.Component.text(" sells for about " + price.get() + " each.")));
    }

    private void leaveConversation(CommandSender sender) {
        if (sender instanceof Player player) {
            conversations.end(player);
        }
    }

    private void dummy(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<red>You don't have permission.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Run this in-game where you want the dummy.");
            return;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("spawn")) {
            dummies.spawnDummy(player.getLocation());
            sender.sendRichMessage("<green>Spawned an adaptive combat dummy. Attack it — it learns.");
            return;
        }
        sender.sendRichMessage("<red>Usage: /rpg dummy spawn");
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
        sender.sendRichMessage("<gold>GrassRPG <gray>— <white>balance<gray>, <white>pay<gray>, <white>skills<gray>, <white>rep<gray>, <white>job<gray>, <white>recipes<gray>, <white>craft <id><gray>, <white>bake");
        if (sender.hasPermission("rpg.admin")) {
            sender.sendRichMessage("<dark_gray>admin: /rpg give <amount>, /rpg addxp <skill> <amount>, /rpg npc spawn|talker|merchant, /rpg dummy spawn, /rpg shop");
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
            List<String> subs = new ArrayList<>(List.of("balance", "pay", "skills", "rep", "job", "recipes", "craft", "bake", "worth", "leave"));
            if (sender.hasPermission("rpg.admin")) {
                subs.add("give");
                subs.add("addxp");
                subs.add("npc");
                subs.add("dummy");
                subs.add("shop");
            }
            return prefix(subs, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("worth")) {
            List<String> items = new ArrayList<>();
            for (org.bukkit.Material m : org.bukkit.Material.values()) {
                if (!m.isLegacy() && m.isItem() && !m.isAir()) {
                    items.add(m.getKey().getKey());
                }
            }
            return prefix(items, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("pay")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return prefix(names, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("job")) {
            return prefix(new ArrayList<>(List.of("list", "join", "leave")), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("job") && args[1].equalsIgnoreCase("join")) {
            List<String> ids = new ArrayList<>();
            Jobs.all().forEach(j -> ids.add(j.id()));
            return prefix(ids, args[2]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("npc") && sender.hasPermission("rpg.admin")) {
            return prefix(new ArrayList<>(List.of("spawn", "talker", "merchant", "sethome", "settavern")), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("dummy") && sender.hasPermission("rpg.admin")) {
            return prefix(new ArrayList<>(List.of("spawn")), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("craft")) {
            List<String> ids = new ArrayList<>();
            Recipes.all().forEach(r -> ids.add(r.id()));
            return prefix(ids, args[1]);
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
