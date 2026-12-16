package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.guild.Guild;
import dev.minigame.rpg.guild.GuildService;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Rank;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Guilds, as players meet them: {@code /guild}, the guild chat {@code /gc}, the tag in front of
 * members' names, and the guild's share in what its members learn.
 */
final class GuildCommand implements CommandExecutor, TabCompleter, Listener {

    private static final List<String> SUBCOMMANDS = List.of("create", "info", "invite", "join", "leave", "members", "deposit", "withdraw",
            "list", "kick", "promote", "demote", "leader", "disband", "chat");

    private final GuildService guilds;
    private final KingdomService kingdoms;
    private final Fighter fighters;

    GuildCommand(GuildService guilds, KingdomService kingdoms, Fighter fighters) {
        this.guilds = guilds;
        this.kingdoms = kingdoms;
        this.fighters = fighters;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendRichMessage("<red>Only players can do that.");
            return true;
        }
        try {
            if (command.getName().equalsIgnoreCase("gc")) {
                chat(p, String.join(" ", args));
            } else {
                run(p, args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT), args);
            }
        } catch (IllegalStateException e) {
            p.sendRichMessage("<red>" + e.getMessage());
        }
        return true;
    }

    private void run(Player p, String sub, String[] args) {
        UUID me = p.getUniqueId();
        switch (sub) {
            case "create", "found" -> create(p, args);
            case "info" -> info(p, rest(args, 1));
            case "invite" -> invite(p, args);
            case "join", "accept" -> join(p, rest(args, 1));
            case "leave" -> {
                Guild g = guilds.leave(me);
                showTag(p);
                p.sendRichMessage("<gray>You left <white>" + g.name() + "</white>.");
                tell(g, "<yellow><white>" + p.getName() + "</white> left the guild.");
            }
            case "members" -> members(p);
            case "deposit", "donate" -> deposit(p, args);
            case "withdraw" -> withdraw(p, args);
            case "list", "top" -> list(p);
            case "kick" -> {
                UUID target = member(p, args);
                Guild g = guilds.kick(me, target);
                tell(g, "<yellow><white>" + nameOf(target) + "</white> was removed from the guild.");
                Player gone = Bukkit.getPlayer(target);
                if (gone != null) {
                    showTag(gone);
                    gone.sendRichMessage("<red>You were removed from the guild <white>" + g.name() + "</white>.");
                }
            }
            case "promote", "demote" -> {
                boolean up = sub.equals("promote");
                UUID target = member(p, args);
                Guild g = guilds.setRank(me, target, up ? Rank.OFFICER : Rank.MEMBER);
                tell(g, "<gold><white>" + nameOf(target) + "</white> is now " + (up ? "an officer" : "a plain member") + " of the guild.");
            }
            case "leader" -> {
                UUID target = member(p, args);
                tell(guilds.setLeader(me, target), "<gold><white>" + nameOf(target) + "</white> now leads the guild.");
            }
            case "disband" -> disband(p, args);
            case "chat" -> chat(p, rest(args, 1));
            default -> help(p);
        }
    }

    private static String rest(String[] args, int from) {
        return args.length <= from ? "" : String.join(" ", Arrays.copyOfRange(args, from, args.length)).trim();
    }

    /** {@code /guild create <tag> <name>}: the tag is one word, so the name can have spaces. */
    private void create(Player p, String[] args) {
        if (args.length < 3) {
            p.sendRichMessage("<red>Usage: /guild create <tag> <name>  <gray>(e.g. /guild create WOLF The Wolf Pack). It costs <yellow>"
                    + GuildService.COST + "</yellow>.");
            return;
        }
        String name = rest(args, 2);
        guilds.check(name, args[1], p.getUniqueId());
        if (!pay(p, GuildService.COST)) {
            return;
        }
        Guild g = guilds.create(name, args[1], p.getUniqueId());
        showTag(p);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1f);
        p.sendRichMessage("<green>You founded the guild <white>" + g.name() + " <gold>[" + g.tag() + "]</gold></white>!");
        p.sendRichMessage("<gray>Bring friends with <white>/guild invite <player></white>, whatever kingdom they're from. "
                + "The guild levels up as its members fight and finish quests.");
    }

    private boolean pay(Player p, Money amount) {
        try {
            purse(p).withdraw(amount);
            return true;
        } catch (InsufficientFundsException e) {
            p.sendRichMessage("<red>That takes <yellow>" + amount + "</yellow> and you have <yellow>" + e.available() + "</yellow>.");
            return false;
        }
    }

    private Purse purse(Player p) {
        return fighters.profile(p).purse();
    }

    private void info(Player p, String which) {
        Optional<Guild> found = which.isEmpty() ? guilds.guildOf(p.getUniqueId()) : guilds.byName(which);
        if (found.isEmpty()) {
            if (which.isEmpty()) {
                p.sendRichMessage("<gray>You aren't in a guild. A guild is a band of adventurers from any kingdom, with its own chat, bank "
                        + "and level. Start one with <white>/guild create <tag> <name></white> (<yellow>" + GuildService.COST
                        + "</yellow>), or ask for an invite.");
            } else {
                p.sendRichMessage("<red>No guild by that name.");
            }
            return;
        }
        Guild g = found.get();
        p.sendRichMessage("<gold>Guild <white>" + g.name() + " <gold>[" + g.tag() + "]</gold></white>, level <yellow>" + g.level() + "</yellow>"
                + (g.xpToNext() > 0 ? " <dark_gray>(" + g.xpToNext() + " xp to the next)" : " <dark_gray>(the highest)"));
        p.sendRichMessage("<gray>Leader: <white>" + nameOf(g.leader()) + "</white>  Members: <white>" + g.members().size() + " of " + g.room());
        p.sendRichMessage("<gray>Members get <aqua>" + g.bonusPercent() + "% more xp</aqua> from monsters and can't hurt each other.");
        if (g.isMember(p.getUniqueId())) {
            p.sendRichMessage("<gray>Bank: <yellow>" + g.bank().balance() + "</yellow>.  Guild chat: <white>/gc <message></white>");
        }
    }

    private void invite(Player p, String[] args) {
        if (args.length < 2) {
            p.sendRichMessage("<red>Usage: /guild invite <player>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            p.sendRichMessage("<red>That player isn't on this server right now.");
            return;
        }
        Guild g = guilds.invite(p.getUniqueId(), target.getUniqueId());
        long minutes = GuildService.INVITE_LIFETIME.toMinutes();
        p.sendRichMessage("<green>Invited <white>" + target.getName() + "</white>. They have " + minutes + " minutes to accept.");
        target.sendRichMessage("<gold>" + p.getName() + " invited you to the guild <white>" + g.name() + "</white>. "
                + "<click:run_command:'/guild join " + g.tag() + "'><green><u>Click here</u></green></click> or type <white>/guild join "
                + g.tag() + "</white> within " + minutes + " minutes.");
    }

    private void join(Player p, String which) {
        var open = guilds.invitesFor(p.getUniqueId());
        UUID target;
        if (!which.isEmpty()) {
            target = guilds.byName(which).map(Guild::id).orElseThrow(() -> new IllegalStateException("No guild by that name."));
        } else if (open.size() == 1) {
            target = open.iterator().next();
        } else {
            throw new IllegalStateException(open.isEmpty() ? "You have no open invites. Ask a guild's leader or officer for one."
                    : "You have several invites. Pick one with /guild join <tag>.");
        }
        Guild g = guilds.accept(p.getUniqueId(), target);
        showTag(p);
        tell(g, "<green><white>" + p.getName() + "</white> joined the guild!");
    }

    private void members(Player p) {
        Guild g = guilds.require(p.getUniqueId());
        p.sendRichMessage("<gold>Members of <white>" + g.name() + "</white> (" + g.members().size() + " of " + g.room() + "):");
        g.members().entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(e -> p.sendRichMessage("<gray> • "
                + (Bukkit.getPlayer(e.getKey()) != null ? "<green>" : "<gray>") + nameOf(e.getKey()) + " <dark_gray>(" + title(e.getValue())
                + kingdoms.kingdomOf(e.getKey()).map(Kingdom::name).map(k -> ", of " + k).orElse("") + ")"));
    }

    private static String title(Rank rank) {
        return rank == Rank.FOUNDER ? "leader" : rank.name().toLowerCase(Locale.ROOT);
    }

    private void deposit(Player p, String[] args) {
        Guild g = guilds.require(p.getUniqueId());
        Money amount = amount(args, "deposit");
        if (pay(p, amount)) {
            g.bank().deposit(amount);
            tell(g, "<green><white>" + p.getName() + "</white> put <yellow>" + amount + "</yellow> in the guild bank. It holds <yellow>"
                    + g.bank().balance() + "</yellow>.");
        }
    }

    private void withdraw(Player p, String[] args) {
        Guild g = guilds.managed(p.getUniqueId());
        Money amount = amount(args, "withdraw");
        try {
            g.bank().withdraw(amount);
        } catch (InsufficientFundsException e) {
            p.sendRichMessage("<red>The guild bank holds only <yellow>" + e.available() + "</yellow>.");
            return;
        }
        purse(p).deposit(amount);
        tell(g, "<yellow><white>" + p.getName() + "</white> took " + amount + " from the guild bank. It holds " + g.bank().balance() + ".");
    }

    private static Money amount(String[] args, String sub) {
        Money amount;
        try {
            amount = Money.parse(rest(args, 1));
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IllegalStateException("Say how much, for example /guild " + sub + " 2s 50c");
        }
        if (amount.isZero() || amount.isNegative()) {
            throw new IllegalStateException("The amount must be more than zero.");
        }
        return amount;
    }

    private void list(Player p) {
        if (guilds.all().isEmpty()) {
            p.sendRichMessage("<gray>No guilds yet. Be the first: <white>/guild create <tag> <name></white>.");
            return;
        }
        p.sendRichMessage("<gold>The greatest guilds:");
        guilds.all().stream().sorted(Comparator.comparingLong(Guild::xp).reversed()).limit(10).forEach(g -> p.sendRichMessage(
                "<gray> • <gold>[" + g.tag() + "]</gold> <white>" + g.name() + "</white> level <yellow>" + g.level() + "</yellow>, "
                        + g.members().size() + (g.members().size() == 1 ? " member" : " members")));
    }

    private void disband(Player p, String[] args) {
        Guild g = guilds.require(p.getUniqueId());
        if (g.leader().equals(p.getUniqueId()) && !rest(args, 1).equalsIgnoreCase("confirm")) {
            p.sendRichMessage("<red>This ends <white>" + g.name() + "</white> for good, its level included. What's in the bank goes to you. "
                    + "If you're sure: <white>/guild disband confirm</white>");
            return;
        }
        guilds.disband(p.getUniqueId());
        tell(g, "<yellow>" + p.getName() + " disbanded the guild <white>" + g.name() + "</white>.");
        Money left = g.bank().balance();
        if (!left.isZero()) {
            g.bank().withdraw(left);
            purse(p).deposit(left);
            p.sendRichMessage("<gray>The <yellow>" + left + "</yellow> in the bank is now yours.");
        }
        online(g).forEach(this::showTag);
    }

    private void chat(Player p, String message) {
        Guild g = guilds.require(p.getUniqueId());
        if (message.isBlank()) {
            p.sendRichMessage("<red>Usage: /gc <message>");
            return;
        }
        Component line = Component.text("[" + g.tag() + "] ", NamedTextColor.GOLD).append(Component.text(p.getName() + ": ", NamedTextColor.GREEN))
                .append(Component.text(message, NamedTextColor.WHITE));
        online(g).forEach(m -> m.sendMessage(line));
        Bukkit.getLogger().info("[guild " + g.tag() + "] " + p.getName() + ": " + message);
    }

    private static void help(Player p) {
        p.sendRichMessage("<gold>/guild <gray>— <white>" + String.join("<gray>, <white>", SUBCOMMANDS) + "<gray>. Guild chat: <white>/gc <message>");
    }

    /** The member of the player's own guild named in a command, online or not. */
    private UUID member(Player p, String[] args) {
        Guild g = guilds.require(p.getUniqueId());
        if (args.length < 2) {
            throw new IllegalStateException("Usage: /guild " + args[0].toLowerCase(Locale.ROOT) + " <player>");
        }
        return g.members().keySet().stream().filter(id -> nameOf(id).equalsIgnoreCase(args[1])).findFirst()
                .orElseThrow(() -> new IllegalStateException("Nobody by that name is in your guild. See /guild members."));
    }

    private static String nameOf(UUID id) {
        Player online = Bukkit.getPlayer(id);
        String name = online != null ? online.getName() : Bukkit.getOfflinePlayer(id).getName();
        return name != null ? name : id.toString().substring(0, 8);
    }

    private static List<Player> online(Guild g) {
        return g.members().keySet().stream().map(id -> (Player) Bukkit.getPlayer(id)).filter(java.util.Objects::nonNull).toList();
    }

    private static void tell(Guild g, String message) {
        online(g).forEach(m -> m.sendRichMessage(message));
    }

    // ------------------------------------------------------------------ levels

    /** What a member learns from a monster, the guild's bonus included. */
    long withBonus(Player p, long xp) {
        double more = guilds.guildOf(p.getUniqueId()).map(g -> xp * g.bonusPercent() / 100.0).orElse(0.0);
        return xp + (long) (more + Math.random()); // rounded by chance, or small kills would never pay it
    }

    /** Counts what a member learned towards the guild's level. */
    void learned(Player p, long xp) {
        Guild g = guilds.guildOf(p.getUniqueId()).orElse(null);
        if (g != null && g.addXp(xp)) {
            tell(g, "<gold>Your guild <white>" + g.name() + "</white> reached level <yellow>" + g.level() + "</yellow>! Members now get <aqua>"
                    + g.bonusPercent() + "% more xp</aqua> from monsters, and there's room for " + g.room() + ".");
            online(g).forEach(m -> m.playSound(m.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1f));
        }
    }

    // ------------------------------------------------------------------ tags

    private Optional<Component> tag(UUID player) {
        return guilds.guildOf(player).map(g -> Component.text("[" + g.tag() + "] ", NamedTextColor.GOLD));
    }

    private void showTag(Player p) {
        p.playerListName(tag(p.getUniqueId()).map(t -> (Component) t.append(Component.text(p.getName(), NamedTextColor.WHITE))).orElse(null));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        showTag(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        tag(e.getPlayer().getUniqueId()).ifPresent(t -> {
            ChatRenderer plain = e.renderer();
            e.renderer((who, name, message, viewer) -> Component.empty().append(t).append(plain.render(who, name, message, viewer)));
        });
    }

    // ------------------------------------------------------------------ typing help

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("gc") || !(sender instanceof Player p)) {
            return List.of();
        }
        if (args.length == 1) {
            return starting(SUBCOMMANDS, args[0]);
        }
        if (args.length != 2) {
            return List.of();
        }
        return starting(switch (args[0].toLowerCase(Locale.ROOT)) {
            case "invite" -> Bukkit.getOnlinePlayers().stream().filter(o -> guilds.guildOf(o.getUniqueId()).isEmpty()).map(Player::getName).toList();
            case "info" -> guilds.all().stream().map(Guild::tag).toList();
            case "join" -> guilds.invitesFor(p.getUniqueId()).stream().flatMap(id -> guilds.byId(id).stream()).map(Guild::tag).toList();
            case "kick", "promote", "demote", "leader" -> guilds.guildOf(p.getUniqueId())
                    .map(g -> g.members().keySet().stream().filter(id -> !id.equals(g.leader())).map(GuildCommand::nameOf).toList()).orElse(List.of());
            default -> List.of();
        }, args[1]);
    }

    private static List<String> starting(List<String> options, String typed) {
        return options.stream().filter(o -> o.regionMatches(true, 0, typed, 0, typed.length())).toList();
    }
}
