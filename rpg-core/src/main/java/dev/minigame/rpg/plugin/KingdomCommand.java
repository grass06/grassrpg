package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Membership;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.title.TitleService;
import dev.minigame.rpg.title.Titles;
import dev.minigame.rpg.worldgen.Blueprint;
import dev.minigame.rpg.worldgen.KingdomBuilder;
import dev.minigame.rpg.worldgen.KingdomGenerator;
import dev.minigame.rpg.worldgen.SiteSurvey;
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

    /** Chunks claimed in each direction from the player: 2 makes a 5x5 square, big enough for any castle. */
    private static final int CLAIM_RADIUS = 2;

    private final KingdomService kingdoms;
    private final WarService wars;
    private final ClaimMap claims;
    private final TitleService titles;
    private final Membership membership;

    public KingdomCommand(KingdomService kingdoms, WarService wars, ClaimMap claims, TitleService titles) {
        this.kingdoms = kingdoms;
        this.wars = wars;
        this.claims = claims;
        this.titles = titles;
        this.membership = new Membership(kingdoms);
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
            case "invite" -> invite(player, args);
            case "join", "accept" -> join(player, args);
            case "members" -> members(player);
            case "kick" -> kick(player, args);
            case "promote" -> setRank(player, args, Rank.OFFICER);
            case "demote" -> setRank(player, args, Rank.MEMBER);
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
            player.sendRichMessage("<gray>Claim the land around you with <white>/kingdom claim</white>.");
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
                player.sendRichMessage("<gray>You aren't in a kingdom. Start one with <white>/kingdom found <name></white>, or ask a founder for an invite.");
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
            ClaimMap.AreaClaim area = claims.claimArea(pos, CLAIM_RADIUS, k.id());
            if (area.claimed() == 0) {
                player.sendRichMessage("<yellow>There's no free land left around here. Walk further out and claim again.");
                return;
            }
            player.sendRichMessage("<green>Claimed <white>" + area.claimed() + "<green> chunks around you for <white>"
                    + k.name() + "<green>. Total: <white>" + claims.count(k.id()) + " chunks.");
            if (area.foreign() > 0) {
                player.sendRichMessage("<gray>Skipped " + area.foreign() + " that belong to another kingdom.");
            }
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
        Blueprint bp = KingdomGenerator.forTerritory(k.id().getMostSignificantBits(), claims.count(k.id()));
        org.bukkit.Location site = player.getLocation();
        site.setY(Math.floor(site.getY() + 0.2)); // paths and farmland are slightly lower than a full block
        if (!siteIsOurs(player, k, site, bp) || !siteIsFlat(player, site, bp)) {
            return;
        }
        player.sendRichMessage("<gray>Raising <white>" + k.name() + "<gray> from the ground...");
        int placed = KingdomBuilder.build(player.getWorld(), site, bp);
        player.sendRichMessage("<green>Built your keep and walls here (<white>" + placed
                + "<green> blocks, " + bp.palette().wall().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + "). Mind the gate on the " + bp.gate().name().toLowerCase(java.util.Locale.ROOT) + " side.");
    }

    /** Refuses a site that reaches onto another kingdom's land. */
    private boolean siteIsOurs(Player player, Kingdom k, org.bukkit.Location site, Blueprint bp) {
        String world = player.getWorld().getName();
        for (int cx = (site.getBlockX() - bp.footprintHalfWidth()) >> 4; cx <= (site.getBlockX() + bp.footprintHalfWidth()) >> 4; cx++) {
            for (int cz = (site.getBlockZ() - bp.footprintHalfLength()) >> 4; cz <= (site.getBlockZ() + bp.footprintHalfLength()) >> 4; cz++) {
                if (claims.owner(new ChunkPos(world, cx, cz)).filter(o -> !o.equals(k.id())).isPresent()) {
                    player.sendRichMessage("<red>Your castle would stand on another kingdom's land here.");
                    return false;
                }
            }
        }
        return true;
    }

    /** Refuses a site that isn't flat, telling the player what to level. */
    private boolean siteIsFlat(Player player, org.bukkit.Location site, Blueprint bp) {
        org.bukkit.World world = player.getWorld();
        SiteSurvey.Ground ground = new SiteSurvey.Ground() {
            @Override
            public boolean solid(int x, int y, int z) {
                var type = world.getBlockAt(x, y, z).getType();
                return type.isSolid() && !org.bukkit.Tag.LEAVES.isTagged(type);
            }

            @Override
            public boolean clear(int x, int y, int z) {
                var block = world.getBlockAt(x, y, z);
                return block.isPassable() && !block.isLiquid();
            }
        };
        SiteSurvey.Result survey = SiteSurvey.survey(ground, site.getBlockX(), site.getBlockY(), site.getBlockZ(),
                bp.footprintHalfWidth(), bp.footprintHalfLength(), bp.totalHeight());
        if (survey.flat()) {
            return true;
        }
        SiteSurvey.Spot spot = survey.nearest();
        player.sendRichMessage("<red>The ground isn't flat enough. Your castle needs a level <white>"
                + (2 * bp.footprintHalfWidth() + 1) + " x " + (2 * bp.footprintHalfLength() + 1)
                + "<red> area centred on you, with nothing in the way.");
        player.sendRichMessage("<gray>" + survey.uneven() + " of " + survey.columns() + " spots are off. The nearest is at <white>x "
                + spot.x() + ", z " + spot.z() + "<gray> ("
                + (spot.problem() == SiteSurvey.Problem.HOLE ? "no solid ground at your level" : "something is in the way") + ").");
        return false;
    }

    private void invite(Player player, String[] args) {
        if (args.length < 2) {
            player.sendRichMessage("<red>Usage: /kingdom invite <player>");
            return;
        }
        Player target = org.bukkit.Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            player.sendRichMessage("<red>That player isn't on this server right now.");
            return;
        }
        try {
            Kingdom k = membership.invite(player.getUniqueId(), target.getUniqueId());
            long minutes = Membership.INVITE_LIFETIME.toMinutes();
            player.sendRichMessage("<green>Invited <white>" + target.getName() + "<green> to <white>" + k.name()
                    + "<green>. They have " + minutes + " minutes to accept.");
            target.sendRichMessage("<gold>" + player.getName() + " invited you to join the kingdom of <white>" + k.name()
                    + "<gold>. <click:run_command:'/kingdom join'><green><u>Click here</u></click><gold> or type <white>/kingdom join "
                    + k.name() + "<gold> within " + minutes + " minutes.");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    /** {@code /kingdom join [kingdom]}; the name can be left out when there is only one open invite. */
    private void join(Player player, String[] args) {
        var open = membership.invitesFor(player.getUniqueId());
        Optional<Kingdom> target;
        if (args.length >= 2) {
            target = kingdoms.byName(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
            if (target.isEmpty()) {
                player.sendRichMessage("<red>No kingdom by that name. See <white>/kingdom list</white>.");
                return;
            }
        } else if (open.size() == 1) {
            target = kingdoms.byId(open.iterator().next());
        } else {
            player.sendRichMessage(open.isEmpty()
                    ? "<yellow>You have no open invites. Ask a kingdom's founder or officer for one."
                    : "<yellow>You have several invites. Pick one with <white>/kingdom join <kingdom></white>.");
            return;
        }
        if (target.isEmpty()) {
            player.sendRichMessage("<red>That kingdom no longer exists.");
            return;
        }
        try {
            Kingdom k = membership.accept(player.getUniqueId(), target.get().id());
            tellMembers(k, "<green><white>" + player.getName() + "</white> joined the kingdom of <white>" + k.name()
                    + "</white>!");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void members(Player player) {
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        player.sendRichMessage("<gold>Members of <white>" + k.get().name() + "<gold>:");
        k.get().members().entrySet().stream().sorted(java.util.Map.Entry.comparingByValue())
                .forEach(e -> player.sendRichMessage("<gray> • <white>" + nameOf(e.getKey()) + " <dark_gray>("
                        + e.getValue().name().toLowerCase(Locale.ROOT) + ")"));
    }

    private void kick(Player player, String[] args) {
        UUID target = memberNamed(player, args);
        if (target == null) {
            return;
        }
        try {
            Kingdom k = membership.kick(player.getUniqueId(), target);
            tellMembers(k, "<yellow><white>" + nameOf(target) + "</white> was removed from the kingdom.");
            Player online = org.bukkit.Bukkit.getPlayer(target);
            if (online != null) {
                online.sendRichMessage("<red>You were removed from the kingdom of <white>" + k.name() + "<red>.");
            }
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    private void setRank(Player player, String[] args, Rank rank) {
        UUID target = memberNamed(player, args);
        if (target == null) {
            return;
        }
        try {
            Kingdom k = membership.setRank(player.getUniqueId(), target, rank);
            tellMembers(k, "<gold><white>" + nameOf(target) + "</white> is now "
                    + (rank == Rank.OFFICER ? "an officer" : "a plain member") + " of <white>" + k.name() + "</white>.");
        } catch (IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    /** Finds a member of the caller's kingdom by name, online or not; null with a message sent if none. */
    private UUID memberNamed(Player player, String[] args) {
        if (args.length < 2) {
            player.sendRichMessage("<red>Usage: /kingdom " + args[0].toLowerCase(Locale.ROOT) + " <player>");
            return null;
        }
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<red>You aren't in a kingdom.");
            return null;
        }
        for (UUID id : k.get().members().keySet()) {
            if (nameOf(id).equalsIgnoreCase(args[1])) {
                return id;
            }
        }
        player.sendRichMessage("<red>Nobody by that name is in your kingdom. See <white>/kingdom members</white>.");
        return null;
    }

    private static void tellMembers(Kingdom k, String message) {
        for (UUID id : k.members().keySet()) {
            Player online = org.bukkit.Bukkit.getPlayer(id);
            if (online != null) {
                online.sendRichMessage(message);
            }
        }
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
        player.sendRichMessage("<gold>/kingdom <gray>— <white>found <name><gray>, <white>info [name]<gray>, <white>claim<gray>, <white>unclaim<gray>, <white>build<gray>, <white>list<gray>, <white>invite <player><gray>, <white>join [kingdom]<gray>, <white>members<gray>, <white>kick <player><gray>, <white>promote <player><gray>, <white>demote <player><gray>, <white>leave<gray>, <white>disband");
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
            return prefix(List.of("found", "info", "claim", "unclaim", "build", "list", "invite", "join",
                    "members", "kick", "promote", "demote", "leave", "disband"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("info")) {
            return prefix(kingdomNames(), args[1]);
        }
        if (args.length == 2 && sender instanceof Player player) {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "invite" -> prefix(org.bukkit.Bukkit.getOnlinePlayers().stream()
                        .filter(p -> kingdoms.kingdomOf(p.getUniqueId()).isEmpty())
                        .map(p -> p.getName()).toList(), args[1]);
                case "join" -> prefix(membership.invitesFor(player.getUniqueId()).stream()
                        .flatMap(id -> kingdoms.byId(id).stream()).map(Kingdom::name).toList(), args[1]);
                case "kick", "promote", "demote" -> prefix(kingdoms.kingdomOf(player.getUniqueId())
                        .map(k -> k.members().keySet().stream().filter(id -> !id.equals(k.founder()))
                                .map(this::nameOf).toList())
                        .orElse(List.of()), args[1]);
                default -> List.of();
            };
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
