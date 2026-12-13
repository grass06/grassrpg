package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.title.TitleService;
import dev.minigame.rpg.title.Titles;
import dev.minigame.rpg.worldgen.Blueprint;
import dev.minigame.rpg.worldgen.KingdomBuilder;
import dev.minigame.rpg.worldgen.KingdomGenerator;
import org.bukkit.Chunk;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The {@code /kingdom} and {@code /war} commands — the in-game face of the kingdom/claim/title/war
 * logic in {@code dev.minigame.rpg.kingdom}. One handler serves both commands, dispatching on the
 * command name. All the rules (unique names, one kingdom per player, claim overlap, war transitions)
 * live in the services; this class only translates them to and from chat.
 */
public final class KingdomCommand implements CommandExecutor, TabCompleter {

    private final KingdomService kingdoms;
    private final WarService wars;
    private final ClaimMap claims;
    private final TitleService titles;

    public KingdomCommand(KingdomService kingdoms, WarService wars, ClaimMap claims, TitleService titles) {
        this.kingdoms = kingdoms;
        this.wars = wars;
        this.claims = claims;
        this.titles = titles;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("war")) {
            return war(sender, args);
        }
        return kingdom(sender, args);
    }

    // ---------------------------------------------------------------- /kingdom

    private boolean kingdom(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can run /kingdom.");
            return true;
        }
        String sub = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "found", "create" -> found(player, args);
            case "info" -> info(player, args);
            case "claim" -> claim(player);
            case "unclaim" -> unclaim(player);
            case "build" -> build(player);
            case "leave" -> leave(player);
            case "disband" -> disband(player);
            case "list" -> list(player);
            default -> kingdomHelp(player);
        }
        return true;
    }

    private void found(Player player, String[] args) {
        if (args.length < 2) {
            player.sendRichMessage("<red>Usage: /kingdom found <name>");
            return;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        try {
            Kingdom k = kingdoms.create(name, player.getUniqueId());
            player.sendRichMessage("<green>You founded the kingdom of <white>" + k.name() + "<green>! You are its founder.");
            if (titles.has(player.getUniqueId(), Titles.FIRST_KING.id())) {
                player.sendRichMessage("<gold>You earned the title <yellow>" + Titles.FIRST_KING.displayName()
                        + "<gold> — the very first kingdom on the server.");
            }
            player.sendRichMessage("<gray>Claim the land you're standing on with <white>/kingdom claim</white>.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void info(Player player, String[] args) {
        Optional<Kingdom> target = args.length >= 2
                ? kingdoms.byName(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)))
                : kingdoms.kingdomOf(player.getUniqueId());
        if (target.isEmpty()) {
            if (args.length >= 2) {
                player.sendRichMessage("<red>No kingdom by that name.");
            } else {
                player.sendRichMessage("<gray>You aren't in a kingdom. <white>/kingdom found <name></white> to start one.");
            }
            return;
        }
        Kingdom k = target.get();
        player.sendRichMessage("<gold>Kingdom of <white>" + k.name());
        String founderName = nameOf(k.founder());
        player.sendRichMessage("<gray>Founder: <white>" + founderName
                + (titles.has(k.founder(), Titles.FIRST_KING.id()) ? " <yellow>[First King]" : ""));
        player.sendRichMessage("<gray>Members: <white>" + k.memberCount()
                + "<gray>  Claims: <white>" + claims.count(k.id()) + " chunks");
        player.sendRichMessage("<gray>Treasury: <yellow>" + k.treasury().balance());
        List<War> active = wars.ongoingWarsOf(k.id());
        if (!active.isEmpty()) {
            player.sendRichMessage("<red>At war: <white>" + active.size() + " ongoing");
        }
    }

    private void claim(Player player) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        ChunkPos pos = chunkOf(player);
        try {
            claims.claim(pos, k.id());
            player.sendRichMessage("<green>Claimed this chunk for <white>" + k.name()
                    + "<green>. Total: <white>" + claims.count(k.id()) + " chunks.");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>This chunk is already claimed by another kingdom.");
        }
    }

    private void unclaim(Player player) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        ChunkPos pos = chunkOf(player);
        if (claims.owner(pos).filter(id -> id.equals(k.id())).isEmpty()) {
            player.sendRichMessage("<red>Your kingdom doesn't own this chunk.");
            return;
        }
        claims.unclaim(pos, k.id());
        player.sendRichMessage("<gray>Released this chunk.");
    }

    private void build(Player player) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        // The kingdom's own id seeds its look, so it always generates the same way; size grows with land.
        int area = Math.max(1, claims.count(k.id()));
        Blueprint bp = KingdomGenerator.generate(k.id().getMostSignificantBits(), area);
        player.sendRichMessage("<gray>Raising <white>" + k.name() + "<gray> from the ground...");
        int placed = KingdomBuilder.build(player.getWorld(), player.getLocation(), bp);
        player.sendRichMessage("<green>Built your keep and walls here (<white>" + placed
                + "<green> blocks, " + bp.palette().wall().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + "). Mind the gate on the " + bp.gate().name().toLowerCase(java.util.Locale.ROOT) + " side.");
    }

    private void leave(Player player) {
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        try {
            kingdoms.leave(player.getUniqueId());
            player.sendRichMessage("<gray>You left <white>" + k.get().name() + "<gray>.");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void disband(Player player) {
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        if (!k.get().founder().equals(player.getUniqueId())) {
            player.sendRichMessage("<red>Only the founder can disband the kingdom.");
            return;
        }
        kingdoms.disband(k.get().id());
        player.sendRichMessage("<gray>You disbanded <white>" + k.get().name() + "<gray>. Its land is free again.");
    }

    private void list(Player player) {
        if (kingdoms.count() == 0) {
            player.sendRichMessage("<gray>No kingdoms yet. Be the first — <white>/kingdom found <name></white>.");
            return;
        }
        player.sendRichMessage("<gold>Kingdoms (<white>" + kingdoms.count() + "<gold>):");
        for (Kingdom k : kingdoms.all()) {
            player.sendRichMessage("<gray> • <white>" + k.name() + " <dark_gray>— " + k.memberCount()
                    + " members, " + claims.count(k.id()) + " chunks");
        }
    }

    private void kingdomHelp(Player player) {
        player.sendRichMessage("<gold>/kingdom <gray>— <white>found <name><gray>, <white>info [name]<gray>, <white>claim<gray>, <white>unclaim<gray>, <white>build<gray>, <white>list<gray>, <white>leave<gray>, <white>disband");
    }

    // -------------------------------------------------------------------- /war

    private boolean war(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can run /war.");
            return true;
        }
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "declare" -> warDeclare(player, args);
            case "accept" -> warAccept(player, args);
            case "end", "truce" -> warEnd(player, args);
            case "surrender", "yield" -> warSurrender(player, args);
            case "list" -> warList(player);
            default -> player.sendRichMessage("<gold>/war <gray>— <white>declare <kingdom><gray>, <white>accept <kingdom><gray>, <white>end <kingdom><gray>, <white>surrender <kingdom><gray>, <white>list");
        }
        return true;
    }

    private void warDeclare(Player player, String[] args) {
        Kingdom mine = managedKingdom(player);
        if (mine == null) {
            return;
        }
        Kingdom other = otherKingdom(player, args);
        if (other == null) {
            return;
        }
        try {
            wars.declare(mine.id(), other.id());
            player.sendRichMessage("<red>" + mine.name() + " has declared war on <white>" + other.name() + "<red>!");
        } catch (IllegalArgumentException | IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void warAccept(Player player, String[] args) {
        Kingdom mine = managedKingdom(player);
        if (mine == null) {
            return;
        }
        Kingdom other = otherKingdom(player, args);
        if (other == null) {
            return;
        }
        Optional<War> war = wars.ongoingWarBetween(mine.id(), other.id());
        if (war.isEmpty()) {
            player.sendRichMessage("<red>No war has been declared between you.");
            return;
        }
        try {
            wars.activate(war.get().id());
            player.sendRichMessage("<red>The war with <white>" + other.name() + "<red> is now active.");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void warEnd(Player player, String[] args) {
        Kingdom mine = managedKingdom(player);
        if (mine == null) {
            return;
        }
        Kingdom other = otherKingdom(player, args);
        if (other == null) {
            return;
        }
        Optional<War> war = wars.ongoingWarBetween(mine.id(), other.id());
        if (war.isEmpty()) {
            player.sendRichMessage("<gray>You aren't at war with them.");
            return;
        }
        wars.end(war.get().id(), WarOutcome.TRUCE);
        player.sendRichMessage("<green>A truce ends the war between <white>" + mine.name() + "<green> and <white>"
                + other.name() + "<green>.");
    }

    private void warSurrender(Player player, String[] args) {
        Kingdom mine = managedKingdom(player);
        if (mine == null) {
            return;
        }
        Kingdom other = otherKingdom(player, args);
        if (other == null) {
            return;
        }
        Optional<War> war = wars.ongoingWarBetween(mine.id(), other.id());
        if (war.isEmpty()) {
            player.sendRichMessage("<gray>You aren't at war with them.");
            return;
        }
        wars.surrender(war.get().id(), mine.id());
        WarConclusion.conclude(war.get(), kingdoms, claims);
    }

    private void warList(Player player) {
        Optional<Kingdom> mine = kingdoms.kingdomOf(player.getUniqueId());
        if (mine.isEmpty()) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        List<War> ongoing = wars.ongoingWarsOf(mine.get().id());
        if (ongoing.isEmpty()) {
            player.sendRichMessage("<gray>Your kingdom is at peace.");
            return;
        }
        player.sendRichMessage("<gold>Your wars:");
        for (War w : ongoing) {
            UUID foe = w.attacker().equals(mine.get().id()) ? w.defender() : w.attacker();
            String foeName = kingdoms.byId(foe).map(Kingdom::name).orElse("unknown");
            player.sendRichMessage("<gray> • <white>" + foeName + " <dark_gray>(" + w.state() + ") <gray>score <white>"
                    + w.scoreOf(mine.get().id()) + " - " + w.scoreOf(foe) + " <dark_gray>(first to "
                    + WarService.SCORE_TO_WIN + ")");
        }
    }

    // ---------------------------------------------------------------- helpers

    /** The caller's kingdom if they may act for it (founder or officer), else null with a message sent. */
    private Kingdom managedKingdom(Player player) {
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<red>You aren't in a kingdom. <white>/kingdom found <name></white> first.");
            return null;
        }
        Rank rank = k.get().rankOf(player.getUniqueId()).orElse(Rank.MEMBER);
        if (rank == Rank.MEMBER) {
            player.sendRichMessage("<red>Only a founder or officer can do that.");
            return null;
        }
        return k.get();
    }

    private Kingdom otherKingdom(Player player, String[] args) {
        if (args.length < 2) {
            player.sendRichMessage("<red>Usage: /war " + args[0].toLowerCase(Locale.ROOT) + " <kingdom>");
            return null;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        Optional<Kingdom> other = kingdoms.byName(name);
        if (other.isEmpty()) {
            player.sendRichMessage("<red>No kingdom named <white>" + name + "<red>.");
            return null;
        }
        return other.get();
    }

    private static ChunkPos chunkOf(Player player) {
        Chunk c = player.getLocation().getChunk();
        return new ChunkPos(player.getWorld().getName(), c.getX(), c.getZ());
    }

    private String nameOf(UUID id) {
        Player online = org.bukkit.Bukkit.getPlayer(id);
        if (online != null) {
            return online.getName();
        }
        String stored = org.bukkit.Bukkit.getOfflinePlayer(id).getName();
        return stored != null ? stored : id.toString().substring(0, 8);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("war")) {
            if (args.length == 1) {
                return prefix(List.of("declare", "accept", "end", "surrender", "list"), args[0]);
            }
            if (args.length == 2) {
                return prefix(kingdomNames(), args[1]);
            }
            return List.of();
        }
        if (args.length == 1) {
            return prefix(List.of("found", "info", "claim", "unclaim", "build", "list", "leave", "disband"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("info")) {
            return prefix(kingdomNames(), args[1]);
        }
        return List.of();
    }

    private List<String> kingdomNames() {
        List<String> names = new ArrayList<>();
        for (Kingdom k : kingdoms.all()) {
            names.add(k.name());
        }
        return names;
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
