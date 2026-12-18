package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.ClaimLimit;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.Membership;
import dev.minigame.rpg.kingdom.Rank;
import dev.minigame.rpg.kingdom.SpawnZone;
import dev.minigame.rpg.kingdom.War;
import dev.minigame.rpg.kingdom.WarOutcome;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.title.TitleService;
import dev.minigame.rpg.title.Titles;
import dev.minigame.rpg.worldgen.CityBuilder;
import dev.minigame.rpg.worldgen.CityLayout;
import dev.minigame.rpg.worldgen.Site;
import org.bukkit.Chunk;
import org.bukkit.Location;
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

    /** Chunks claimed in each direction from the player: 2 makes a 5x5 square, enough for a new city. */
    private static final int CLAIM_RADIUS = 2;

    private static final String MORE_LAND = "<gray>Every member brings room for <white>" + ClaimLimit.PER_MEMBER
            + "</white> more and every level of the capital for <white>" + ClaimLimit.PER_CAPITAL_LEVEL
            + "</white>, or the treasury can buy more with <white>/kingdom buyland [chunks]</white>."
            + " You can give up land you don't need with <white>/kingdom unclaim</white>.";

    private final SiteFinder finder;
    private final KingdomService kingdoms;
    private final WarService wars;
    private final ClaimMap claims;
    private final TitleService titles;
    private final Membership membership;
    private final ProfileService profiles;
    private final CityWorks works;
    private final SpawnZone spawn;
    private final CrownLedger ledger;

    KingdomCommand(KingdomService kingdoms, WarService wars, ClaimMap claims, TitleService titles,
                          ProfileService profiles, CityWorks works,
                          SiteFinder finder, SpawnZone spawn, CrownLedger ledger) {
        this.ledger = ledger;
        this.spawn = spawn;
        this.finder = finder;
        this.kingdoms = kingdoms;
        this.wars = wars;
        this.claims = claims;
        this.titles = titles;
        this.membership = new Membership(kingdoms);
        this.profiles = profiles;
        this.works = works;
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
            case "build" -> build(player, args);
            case "donate", "fund", "deposit" -> donate(player, args);
            case "expand" -> expand(player, args);
            case "buyland" -> buyLand(player, args);
            case "cities", "towns" -> cities(player);
            case "invite" -> invite(player, args);
            case "join", "accept" -> join(player, args);
            case "members" -> members(player);
            case "kick" -> kick(player, args);
            case "promote" -> setRank(player, args, Rank.OFFICER);
            case "demote" -> setRank(player, args, Rank.MEMBER);
            case "leave" -> leave(player);
            case "disband" -> disband(player, args);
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
        if (k.natural()) {
            describeNatural(player, k);
            return;
        }
        String founderName = nameOf(k.founder());
        player.sendRichMessage("<gray>Founder: <white>" + founderName
                + (titles.has(k.founder(), Titles.FIRST_KING.id()) ? " <yellow>[First King]" : ""));
        player.sendRichMessage("<gray>Members: <white>" + k.memberCount()
                + "<gray>  Land: <white>" + claims.count(k.id()) + " chunks</white>. Claimed besides its cities: <white>"
                + works.outerClaims(k) + " of " + ClaimLimit.of(k)
                + (k.boughtLand() > 0 ? " <dark_gray>(" + k.boughtLand() + " bought)" : ""));
        player.sendRichMessage("<gray>Treasury: <yellow>" + k.treasury().balance());
        k.capital().ifPresent(c -> player.sendRichMessage("<gray>Capital: <white>level " + c.level() + "</white> at "
                + describe(c) + c.nextCost().map(m -> ", next level costs <yellow>" + m + "</yellow>").orElse(", fully grown")
                + ". Cities: <white>" + k.cities().size() + " of " + k.cityLimit() + "</white>"));
        ledger.overlords().forEach((vassal, lord) -> {
            if (lord.equals(k.id())) {
                kingdoms.byId(vassal).ifPresent(v -> player.sendRichMessage("<gray>Receives tribute from: <white>" + v.name()));
            }
        });
        List<War> active = wars.ongoingWarsOf(k.id());
        if (!active.isEmpty()) {
            player.sendRichMessage("<red>At war: <white>" + active.size() + " ongoing");
        }
    }

    /** A kingdom that was always there. */
    private void describeNatural(Player player, Kingdom k) {
        player.sendRichMessage("<gray>Ruled by <white>" + Crowns.ruler(k) + "</white>, one of the old kingdoms.");
        Optional<War> war = kingdoms.kingdomOf(player.getUniqueId()).flatMap(mine -> wars.ongoingWarBetween(mine.id(), k.id()));
        player.sendRichMessage("<gray>Its cities, and the points for taking them in a war:");
        for (City c : k.cities()) {
            boolean capital = k.capital().filter(c::equals).isPresent();
            player.sendRichMessage("<gray> • <white>" + c.name() + "</white>" + (capital ? " <gold>[capital]</gold>" : "") + " at <white>" + c.x()
                    + ", " + c.z() + "</white>, " + way(player, c) + " <dark_gray>(" + CrownWars.worth(c, capital) + ")"
                    + (war.filter(w -> ledger.fallen(w.id(), c.name())).isPresent() ? " <red>fallen" : ""));
        }
        ledger.overlord(k.id()).flatMap(kingdoms::byId)
                .ifPresent(lord -> player.sendRichMessage("<gray>Pays tribute to <white>" + lord.name() + "</white>."));
        if (war.isPresent()) {
            player.sendRichMessage("<red>You're at war with them. <gray>End it with <white>/war end " + k.name() + "</white>.");
        } else {
            player.sendRichMessage("<gray>You can trade with its merchants, or <white>/war declare " + k.name() + "</white>.");
        }
    }

    private static String way(Player player, City c) {
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(c.world());
        return world != player.getWorld() ? "in another world"
                : QuestDesk.way(player.getLocation(), new Location(world, c.x(), c.y(), c.z()));
    }

    private void claim(Player player) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        ChunkPos pos = chunkOf(player);
        try {
            int limit = ClaimLimit.of(k);
            int left = Math.max(0, limit - works.outerClaims(k));
            ClaimMap.AreaClaim area = claims.claimArea(pos, CLAIM_RADIUS, k.id(), left, spawn::reserves);
            if (area.claimed() == 0 && area.overLimit() > 0) {
                player.sendRichMessage("<red>Your kingdom already holds all the land it can: <white>" + limit + "</white> chunks besides its cities.");
                player.sendRichMessage(MORE_LAND);
                return;
            }
            if (area.claimed() == 0 && area.reserved() > 0) {
                player.sendRichMessage("<red>This is too close to spawn. Nobody can claim land within <white>" + SpawnZone.RESERVED * 16
                        + "</white> blocks of it.");
                return;
            }
            if (area.claimed() == 0) {
                player.sendRichMessage("<yellow>There's no free land left around here. Walk further out and claim again.");
                return;
            }
            player.sendRichMessage("<green>Claimed <white>" + area.claimed() + "<green> chunks around you for <white>"
                    + k.name() + "<green>. That's <white>" + works.outerClaims(k) + " of " + limit + "</white> besides its cities.");
            if (area.overLimit() > 0) {
                player.sendRichMessage("<yellow>" + area.overLimit() + " more didn't fit within the limit. " + MORE_LAND);
            }
            if (area.reserved() > 0) {
                player.sendRichMessage("<gray>Skipped " + area.reserved() + " that are too close to spawn.");
            }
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

    /** The first build is the capital; after that, {@code /kingdom build <name>} founds further cities. */
    private void build(Player player, String[] args) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        boolean capital = k.capital().isEmpty();
        String name = capital ? k.name() : String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        if (!capital) {
            if (name.isEmpty()) {
                player.sendRichMessage("<yellow>Your capital already stands at " + describe(k.capital().get())
                        + ". To found another city here, give it a name: <white>/kingdom build <name></white> (costs <white>"
                        + City.FOUNDING_COST + "</white> from the treasury).");
                return;
            }
            if (!KingdomService.isValidName(name)) {
                player.sendRichMessage("<red>A city name must be 3-24 letters, digits, spaces, ' - or _, starting with a letter or digit.");
                return;
            }
        }
        Location site = finder.siteFor(player);
        site.setY(Math.floor(site.getY() + 0.2)); // paths and farmland are slightly lower than a full block
        City city = City.founded(name, site.getWorld().getName(), site.getBlockX(), site.getBlockY(), site.getBlockZ());
        if (!capital && !k.treasury().canAfford(City.FOUNDING_COST)) {
            player.sendRichMessage("<red>A new city costs <yellow>" + City.FOUNDING_COST + "</yellow> and the treasury has <yellow>"
                    + k.treasury().balance() + "</yellow>. Put money in with <white>/kingdom donate <amount></white>.");
            return;
        }
        for (Kingdom other : kingdoms.all()) {
            for (City c : other.cities()) {
                if (c.crowds(city.world(), city.x(), city.z())) {
                    player.sendRichMessage("<red>That's too close to <white>" + c.name() + "</white>. Cities need at least "
                            + City.MIN_DISTANCE + " blocks between them.");
                    return;
                }
            }
        }
        CityLayout layout = CityWorks.layout(k, city, capital);
        CityBuilder builder = works.scout(k, city, layout, site.getWorld());
        CityBuilder.Blocked blocked = builder.checkCastle();
        if (blocked != null) {
            CityLayout.Plot castle = layout.castle();
            player.sendRichMessage("<red>The castle in the middle of the city can't stand here: at <white>x " + blocked.x()
                    + ", z " + blocked.z() + "</white> " + blocked.reason() + ". <gray>It needs about "
                    + (castle.x2() - castle.x1() + 1 + 2 * Site.MARGIN) + " x " + (castle.z2() - castle.z1() + 1 + 2 * Site.MARGIN)
                    + " blocks of fairly level ground around you; small bumps, dips and trees are cleared for you.");
            finder.search(player, k, name, capital);
            return;
        }
        // A city can't be moved, so it's only founded where all of it fits, right up to its wall.
        builder.prepare(City.MAX_LEVEL);
        CityBuilder.Blocked trouble = builder.checkAll();
        if (trouble != null) {
            player.sendRichMessage("<red>There's room for a castle here but not for a whole city: at <white>x " + trouble.x()
                    + ", z " + trouble.z() + "</white> " + trouble.reason() + ". <gray>A full-grown city with its wall is about <white>"
                    + (2 * layout.reachX(City.MAX_LEVEL) + 1) + " x " + (2 * layout.reachZ(City.MAX_LEVEL) + 1)
                    + "</white> blocks. Slopes and drops are evened out for you, but not mountains, ravines or other people's buildings.");
            finder.search(player, k, name, capital);
            return;
        }
        if (capital) {
            k.foundCapital(city);
        } else {
            try {
                k.foundTown(city); // checks the name and the city limit before anything is paid or built
            } catch (IllegalStateException e) {
                player.sendRichMessage("<red>" + e.getMessage());
                return;
            }
            k.treasury().withdraw(City.FOUNDING_COST);
        }
        works.claimFor(k, city, layout);
        builder.buildCastle();
        works.start(k, city);
        tellMembers(k, capital
                ? "<gold>The capital of <white>" + k.name() + "</white> is founded at " + describe(city) + "!"
                : "<gold><white>" + k.name() + "</white> founded the city of <white>" + name + "</white> at " + describe(city) + "!");
        player.sendRichMessage("<gray>Streets and the first buildings are going up around the castle. The gate is on the "
                + layout.castle().front().name().toLowerCase(Locale.ROOT) + " side. " + (capital
                ? "The city grows when the treasury reaches <yellow>" + city.nextCost().orElseThrow()
                        + "</yellow>: <white>/kingdom donate <amount></white>."
                : "Grow it with <white>/kingdom expand " + name + "</white>."));
    }

    /** Any member can put coins in the treasury; the capital grows as soon as there's enough. */
    private void donate(Player player, String[] args) {
        Kingdom k = kingdoms.kingdomOf(player.getUniqueId()).orElse(null);
        if (k == null) {
            player.sendRichMessage("<red>You aren't in a kingdom.");
            return;
        }
        if (args.length < 2) {
            player.sendRichMessage("<red>Usage: /kingdom donate <amount>  (e.g. /kingdom donate 5s)");
            return;
        }
        Money amount;
        try {
            amount = Money.parse(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
        } catch (IllegalArgumentException | ArithmeticException e) {
            player.sendRichMessage("<red>That isn't an amount. Try <white>1g 20s 5c</white>.");
            return;
        }
        if (amount.isZero() || amount.isNegative()) {
            player.sendRichMessage("<red>Amount must be more than zero.");
            return;
        }
        var profile = profiles.get(player.getUniqueId())
                .orElseGet(() -> profiles.load(player.getUniqueId(), player.getName()));
        try {
            profile.purse().withdraw(amount);
        } catch (InsufficientFundsException e) {
            player.sendRichMessage("<red>Not enough coins. You have <yellow>" + e.available() + "</yellow>.");
            return;
        }
        k.treasury().deposit(amount);
        tellMembers(k, "<green><white>" + player.getName() + "</white> gave <yellow>" + amount + "</yellow> to <white>"
                + k.name() + "</white>. Treasury: <yellow>" + k.treasury().balance() + "</yellow>.");
        if (k.capital().isEmpty()) {
            player.sendRichMessage("<gray>There's no capital to expand yet. The founder or an officer can build one with "
                    + "<white>/kingdom build</white>.");
            return;
        }
        growCapital(player, k);
    }

    /**
     * {@code /kingdom expand}: sends builders back to parts of the capital that couldn't be built before,
     * or else grows it if the treasury allows. {@code /kingdom expand <city>}: the same for another city,
     * where only the founder or officers can spend treasury money.
     */
    private void expand(Player player, String[] args) {
        Kingdom k = kingdoms.kingdomOf(player.getUniqueId()).orElse(null);
        if (k == null) {
            player.sendRichMessage("<red>You aren't in a kingdom.");
            return;
        }
        if (k.capital().isEmpty()) {
            player.sendRichMessage("<red>Your kingdom has no capital yet. Build one with <white>/kingdom build</white>.");
            return;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        Optional<City> city = name.isEmpty() ? k.capital() : k.city(name);
        if (city.isPresent() && finish(player, k, city.get())) {
            return;
        }
        if (city.isEmpty()) {
            player.sendRichMessage("<red>Your kingdom has no city by that name. See <white>/kingdom cities</white>.");
        } else if (city.equals(k.capital())) {
            growCapital(player, k);
        } else if (managedKingdom(player) != null) {
            growTown(player, k, city.get());
        }
    }

    /** Sends the builders back if a part of the city that's already paid for is missing and can be built now. */
    private boolean finish(Player player, Kingdom k, City city) {
        if (works.busy(k, city)) {
            player.sendRichMessage("<gray>The builders are still at work in <white>" + city.name() + "</white>.");
            return true;
        }
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(city.world());
        if (world == null) {
            return false;
        }
        CityLayout layout = CityWorks.layout(k, city);
        works.claimFor(k, city, layout);
        CityBuilder builder = works.builder(k, city, layout, world);
        builder.prepare(city.level());
        List<Integer> missing = builder.missing();
        long wall = missing.stream().filter(part -> part >= CityBuilder.WALL_PARTS).count();
        long ready = missing.size() - wall - builder.gaps().size() + (wall > 0 && builder.checkWall() == null ? wall : 0);
        if (ready == 0) {
            return false;
        }
        works.start(k, city);
        player.sendRichMessage("<green>Builders are on their way to <white>" + city.name() + "</white> to add <white>" + ready
                + "</white> missing " + (ready == 1 ? "part" : "parts") + " of the city, at no cost.");
        return true;
    }

    private void growTown(Player player, Kingdom k, City town) {
        Optional<Money> cost = town.nextCost();
        if (cost.isEmpty()) {
            player.sendRichMessage("<gray>" + town.name() + " is fully grown.");
            return;
        }
        if (town.level() >= k.capital().orElseThrow().level()) {
            player.sendRichMessage("<yellow>" + town.name() + " can't outgrow the capital. Expand the capital first.");
            return;
        }
        if (!k.treasury().canAfford(cost.get())) {
            player.sendRichMessage("<red>Expanding " + town.name() + " costs <yellow>" + cost.get()
                    + "</yellow> and the treasury has <yellow>" + k.treasury().balance() + "</yellow>.");
            return;
        }
        if (landReady(player, k, town)) {
            k.treasury().withdraw(cost.get());
            k.expandTown(town.name());
            works.start(k, town);
            tellMembers(k, "<gold>The city of <white>" + town.name() + "</white> is growing to level <white>"
                    + (town.level() + 1) + "</white>: " + whatComes(town.level() + 1) + ".");
        }
    }

    /** Expands the capital as far as the treasury covers; money is only spent on levels actually built. */
    private void growCapital(Player player, Kingdom k) {
        while (true) {
            City capital = k.capital().orElseThrow();
            Optional<Money> cost = capital.nextCost();
            if (cost.isEmpty()) {
                player.sendRichMessage("<gray>The capital is fully grown.");
                return;
            }
            if (!k.treasury().canAfford(cost.get())) {
                player.sendRichMessage("<gray>The capital expands to level " + (capital.level() + 1)
                        + " when the treasury reaches <yellow>" + cost.get() + "</yellow>.");
                return;
            }
            if (!landReady(player, k, capital)) {
                return;
            }
            k.treasury().withdraw(cost.get());
            k.expandCapital();
            works.start(k, capital);
            tellMembers(k, "<gold>The capital of <white>" + k.name() + "</white> is growing to level <white>"
                    + (capital.level() + 1) + "</white>: " + whatComes(capital.level() + 1) + ". It can now support <white>" + k.cityLimit()
                    + "</white> cities: found one with <white>/kingdom build <name></white>.");
        }
    }

    private static String whatComes(int level) {
        return switch (level) {
            case 2 -> "trades and homes all around the castle";
            case 3 -> "a new district outside the first";
            case 4 -> "the rest of the outer district";
            case 5 -> "a city wall with towers and four gates";
            default -> "more of the city";
        };
    }

    /**
     * True if nearly all of what a city's next level adds can be built as the land is now, so money never
     * goes into half a district or a wall around nothing. Otherwise explains what's wrong.
     */
    private boolean landReady(Player player, Kingdom k, City city) {
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(city.world());
        if (world == null) {
            player.sendRichMessage("<red>The world " + city.name() + " is in isn't loaded.");
            return false;
        }
        CityLayout layout = CityWorks.layout(k, city);
        works.claimFor(k, city, layout);
        CityBuilder builder = works.builder(k, city, layout, world);
        builder.prepare(city.level() + 1);
        boolean wall = city.level() + 1 == CityLayout.WALL_LEVEL;
        // Cities are only founded where everything fits; this leaves room for what's been built there since.
        List<CityBuilder.Blocked> gaps = builder.gaps();
        int plots = layout.plots().size();
        CityBuilder.Blocked hole = builder.brokenStreet();
        CityBuilder.Blocked first = hole != null ? hole : wall ? builder.checkWall()
                : CityBuilder.nearlyAll(plots - gaps.size(), plots) ? null : gaps.get(0);
        if (first == null) {
            return true;
        }
        player.sendRichMessage("<yellow>There's enough money to expand " + city.name() + ", but "
                + (hole != null ? "its streets would have a hole in them" : wall ? "its wall can't go up yet" : "<white>" + gaps.size() + "</white> of its buildings would have no room")
                + ". At <white>x " + first.x() + ", z " + first.z() + "</white> " + first.reason() + ".");
        player.sendRichMessage("<gray>The money stays in the treasury. Fix that, then use <white>/kingdom expand "
                + city.name() + "</white>.");
        return false;
    }

    private void cities(Player player) {
        Kingdom k = kingdoms.kingdomOf(player.getUniqueId()).orElse(null);
        if (k == null) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        if (k.capital().isEmpty()) {
            player.sendRichMessage("<gray>No cities yet. Build your capital with <white>/kingdom build</white>.");
            return;
        }
        player.sendRichMessage("<gold>Cities of <white>" + k.name() + "</white> (" + k.cities().size() + " of " + k.cityLimit() + "):");
        for (City c : k.cities()) {
            player.sendRichMessage("<gray> • <white>" + c.name() + "</white>"
                    + (k.capital().get().equals(c) ? " <gold>[capital]</gold>" : "") + " level " + c.level() + " at " + describe(c)
                    + ", " + c.built().keySet().stream().filter(p -> p < CityBuilder.WALL_PARTS).count() + " buildings"
                    + c.nextCost().map(m -> ", next level <yellow>" + m + "</yellow>").orElse(", fully grown"));
        }
    }

    private static String describe(City c) {
        return "<white>" + c.x() + ", " + c.y() + ", " + c.z() + "</white>";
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

    private void disband(Player player, String[] args) {
        Optional<Kingdom> k = kingdoms.kingdomOf(player.getUniqueId());
        if (k.isEmpty()) {
            player.sendRichMessage("<gray>You aren't in a kingdom.");
            return;
        }
        if (!k.get().founder().equals(player.getUniqueId())) {
            player.sendRichMessage("<red>Only the founder can disband the kingdom.");
            return;
        }
        if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) {
            player.sendRichMessage("<red>This ends <white>" + k.get().name() + "</white> for good: its members, its land and its "
                    + "cities. The buildings stay, but nobody will live there. "
                    + "If you're sure: <white>/kingdom disband confirm</white>");
            return;
        }
        tellMembers(k.get(), "<yellow>" + player.getName() + " disbanded the kingdom of <white>" + k.get().name()
                + "</white>. Its land is free again.");
        kingdoms.disband(k.get().id());
        wars.endAllExcept(kingdoms.all().stream().map(Kingdom::id).toList());
        Money treasury = k.get().treasury().balance();
        if (!treasury.isZero()) {
            k.get().treasury().withdraw(treasury);
            profiles.load(player.getUniqueId(), player.getName()).purse().deposit(treasury);
            player.sendRichMessage("<gray>The <yellow>" + treasury + "</yellow> in the treasury is now yours.");
        }
    }

    private void list(Player player) {
        List<Kingdom> players = kingdoms.all().stream().filter(k -> !k.natural()).toList();
        player.sendRichMessage(players.isEmpty() ? "<gray>No player has founded a kingdom yet. Be the first — <white>/kingdom found <name></white>."
                : "<gold>Players' kingdoms (<white>" + players.size() + "<gold>):");
        for (Kingdom k : players) {
            player.sendRichMessage("<gray> • <white>" + k.name() + " <dark_gray>— " + k.memberCount()
                    + " members, " + claims.count(k.id()) + " chunks");
        }
        List<Kingdom> old = kingdoms.all().stream().filter(k -> k.natural() && k.capital().isPresent()
                        && k.capital().get().world().equals(player.getWorld().getName()))
                .sorted(java.util.Comparator.comparingDouble(k -> Math.hypot(k.capital().get().x() - player.getX(), k.capital().get().z() - player.getZ())))
                .limit(8).toList();
        if (!old.isEmpty()) {
            player.sendRichMessage("<gold>The old kingdoms nearest to you:");
        }
        for (Kingdom k : old) {
            player.sendRichMessage("<gray> • <click:run_command:'/kingdom info " + k.name() + "'><white><u>" + k.name() + "</u></white></click>, ruled by "
                    + Crowns.ruler(k) + " <dark_gray>— " + k.cities().size() + " cities, capital " + way(player, k.capital().get())
                    + ledger.overlord(k.id()).flatMap(kingdoms::byId).map(l -> ", pays tribute to " + l.name()).orElse(""));
        }
    }

    /**
     * {@code /kingdom buyland [chunks]}: shows the price, or with a number pays it from the treasury and
     * raises the claim limit. Only the founder or officers spend treasury money.
     */
    private void buyLand(Player player, String[] args) {
        Kingdom k = managedKingdom(player);
        if (k == null) {
            return;
        }
        if (args.length < 2) {
            player.sendRichMessage("<gray>The next chunk of land costs <yellow>" + Money.ofCopper(ClaimLimit.price(k.boughtLand(), 1))
                    + "</yellow>, ten cost <yellow>" + Money.ofCopper(ClaimLimit.price(k.boughtLand(), 10))
                    + "</yellow>. Each one costs a little more than the last. Treasury: <yellow>" + k.treasury().balance()
                    + "</yellow>. Buy with <white>/kingdom buyland <chunks></white>.");
            return;
        }
        int count;
        try {
            count = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            count = 0;
        }
        if (count < 1 || count > ClaimLimit.MAX_AT_ONCE) {
            player.sendRichMessage("<red>Buy between 1 and " + ClaimLimit.MAX_AT_ONCE + " chunks at a time.");
            return;
        }
        Money cost = Money.ofCopper(ClaimLimit.price(k.boughtLand(), count));
        if (!k.treasury().canAfford(cost)) {
            player.sendRichMessage("<red>" + count + " chunks cost <yellow>" + cost + "</yellow> and the treasury has <yellow>"
                    + k.treasury().balance() + "</yellow>. Put money in with <white>/kingdom donate <amount></white>.");
            return;
        }
        k.treasury().withdraw(cost);
        k.addBoughtLand(count);
        String line = "<green>" + player.getName() + " bought room for <white>" + count + "</white> more chunks for <yellow>" + cost
                + "</yellow>. " + k.name() + " can now claim <white>" + ClaimLimit.of(k) + "</white> besides its cities.";
        for (UUID member : k.members().keySet()) {
            Player p = org.bukkit.Bukkit.getPlayer(member);
            if (p != null) {
                p.sendRichMessage(line);
            }
        }
    }

    private void kingdomHelp(Player player) {
        player.sendRichMessage("<gold>/kingdom <gray>— <white>found <name><gray>, <white>info [name]<gray>, <white>claim<gray>, <white>unclaim<gray>, <white>build [city]<gray>, <white>donate <amount><gray>, <white>expand [city]<gray>, <white>buyland [chunks]<gray>, <white>cities<gray>, <white>list<gray>, <white>invite <player><gray>, <white>join [kingdom]<gray>, <white>members<gray>, <white>kick <player><gray>, <white>promote <player><gray>, <white>demote <player><gray>, <white>leave<gray>, <white>disband");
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
        if (other.natural()) {
            invade(player, mine, other);
            return;
        }
        try {
            wars.declare(mine.id(), other.id());
            tellMembers(mine, "<red>" + mine.name() + " has declared war on <white>" + other.name()
                    + "</white>! It begins if they accept.");
            tellMembers(other, "<red><white>" + mine.name() + "</white> has declared war on you! Your officers can <white>/war accept "
                    + mine.name() + "</white>, or turn it down with <white>/war end " + mine.name() + "</white>.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
        }
    }

    /** The kingdoms that were always there don't refuse a war; it begins at once. */
    private void invade(Player player, Kingdom mine, Kingdom other) {
        if (ledger.overlord(other.id()).filter(mine.id()::equals).isPresent()) {
            player.sendRichMessage("<red>" + other.name() + " already pays you tribute.");
            return;
        }
        long rest = ledger.resting(other.id(), mine.id());
        if (rest > 0) {
            long minutes = rest / 60_000 + 1;
            player.sendRichMessage("<red>There's peace between you for another " + (minutes >= 120 ? minutes / 60 + " hours." : minutes + " minutes."));
            return;
        }
        try {
            War w = wars.declare(mine.id(), other.id());
            wars.accept(w.id(), other.id());
        } catch (IllegalArgumentException | IllegalStateException e) {
            player.sendRichMessage("<red>" + e.getMessage());
            return;
        }
        org.bukkit.Bukkit.getServer().sendRichMessage("<red><b>" + mine.name() + "</b> has gone to war with the kingdom of <b>" + other.name() + "</b>!");
        tellMembers(mine, "<gray>To take a city, beat its garrison and then its captain. The first to <white>" + WarService.SCORE_TO_WIN
                + "</white> points wins, and whoever takes the capital wins at once. Their soldiers score for each of you they kill, and their"
                + " raiders will come looking for you. Where their cities are: <white>/kingdom info " + other.name()
                + "</white>. To make peace: <white>/war end " + other.name() + "</white>.");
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
            wars.accept(war.get().id(), mine.id());
            for (Kingdom side : new Kingdom[] {mine, other}) {
                tellMembers(side, "<red>The war between <white>" + other.name() + "</white> and <white>" + mine.name()
                        + "</white> has begun!");
            }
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
        if (other.natural()) {
            wars.offerTruce(war.get().id(), other.id()); // they never wanted it
            ledger.rest(other.id(), mine.id(), CrownWars.TRUCE);
        }
        if (!wars.offerTruce(war.get().id(), mine.id())) {
            tellMembers(mine, "<yellow>You offered <white>" + other.name()
                    + "</white> a truce. The war goes on until they agree.");
            tellMembers(other, "<yellow><white>" + mine.name() + "</white> offers a truce. Agree with <white>/war end "
                    + mine.name() + "</white>.");
            return;
        }
        for (Kingdom side : new Kingdom[] {mine, other}) {
            tellMembers(side, "<green>There is peace between <white>" + mine.name() + "</white> and <white>"
                    + other.name() + "</white>.");
        }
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
        WarConclusion.conclude(war.get(), kingdoms, claims, ledger);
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
            return prefix(List.of("found", "info", "claim", "unclaim", "build", "donate", "expand", "buyland", "cities", "list", "invite", "join",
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
                case "expand" -> prefix(kingdoms.kingdomOf(player.getUniqueId())
                        .map(k -> k.cities().stream().map(City::name).toList()).orElse(List.of()), args[1]);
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
