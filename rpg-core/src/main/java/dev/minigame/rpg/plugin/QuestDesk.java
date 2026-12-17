package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.Lairs;
import dev.minigame.rpg.monster.Natives;
import dev.minigame.rpg.monster.Regions;
import dev.minigame.rpg.quest.Quest;
import dev.minigame.rpg.quest.Quest.Type;
import dev.minigame.rpg.quest.QuestBoard;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Quests, as players meet them: guards have work for anyone who talks to them, other townspeople when
 * asked, and any of them pays out when it's done. While a quest is about a certain place, an arrow
 * above the hotbar shows the way there.
 */
final class QuestDesk {

    private static final Pattern ASKING = Pattern.compile("\\b(quests?|work|bounty|bounties|hunts?|missions?|tasks?|adventures?)\\b", Pattern.CASE_INSENSITIVE);
    private static final long OFFER_CHANGES_MS = 60 * 60_000L;
    private static final int PREY_RANGE = 600;
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private final Fighter fighters;
    private Lairs lairs;
    private Regions regions = Regions.NONE;
    private final Map<UUID, Quest> offers = new HashMap<>();
    /** Quests each player has been paid for since the server started, so nobody is offered the same one again. */
    private final Map<UUID, Integer> paid = new HashMap<>();
    /** When something else was last shown above the hotbar, so the arrow keeps out of the way. */
    private final Map<UUID, Long> busy = new HashMap<>();

    QuestDesk(Fighter fighters) {
        this.fighters = fighters;
    }

    void setCountry(Lairs lairs, Regions regions) {
        this.lairs = lairs;
        this.regions = regions;
    }

    /** Someone in town is being talked to: they pay for finished work, and guards offer more. */
    void greet(Player p, UUID npc, String name, String role) {
        Quest q = fighters.profile(p).quest();
        if (q != null && q.complete()) {
            pay(p, name, q);
        } else if (q == null && role.equals("guard")) {
            offer(p, npc, name);
        }
    }

    /** True if what the player said was a question about work, which has then been answered. */
    boolean asked(Player p, UUID npc, String name, String said) {
        if (!ASKING.matcher(said).find()) {
            return false;
        }
        Quest q = fighters.profile(p).quest();
        if (q == null) {
            offer(p, npc, name);
        } else {
            p.sendRichMessage("<yellow>" + name + ": <white>You've already got something to do.");
            show(p);
        }
        return true;
    }

    private void offer(Player p, UUID npc, String name) {
        long seed = (npc == null ? 0 : npc.getLeastSignificantBits()) ^ p.getUniqueId().getMostSignificantBits()
                ^ System.currentTimeMillis() / OFFER_CHANGES_MS * 0x9E3779B9L
                ^ paid.getOrDefault(p.getUniqueId(), 0) * 0x85EBCA6BL;
        Quest q = QuestBoard.offer(seed, fighters.best(p), name, prey(p.getLocation()), lairs.buildingsNear(p.getLocation()));
        if (place(p, q).isEmpty() && q.type() != Type.HUNT) {
            q = QuestBoard.offer(seed, 1, name); // nothing of the kind in reach, so something simpler
        }
        offers.put(p.getUniqueId(), q);
        p.sendRichMessage("<yellow>" + name + ": <white>There's work, if you want it. <gold>" + q.task() + "<white>."
                + place(p, q).map(at -> " Last I heard, " + way(p.getLocation(), at) + ".").orElse(""));
        p.sendRichMessage("<gray>Pays <yellow>" + Money.ofCopper(q.coins()) + "<gray> and <aqua>" + q.xp()
                + " xp<gray>.  <green><click:run_command:'/rpg quest accept'><hover:show_text:'Take this quest'>[Accept]</hover></click>");
    }

    /** What can be hunted within a walk of here, but not everywhere. */
    private List<String> prey(Location at) {
        Set<String> realms = new TreeSet<>();
        for (int dx = -PREY_RANGE; dx <= PREY_RANGE; dx += PREY_RANGE / 2) {
            for (int dz = -PREY_RANGE; dz <= PREY_RANGE; dz += PREY_RANGE / 2) {
                realms.add(regions.realm(at.getWorld(), at.getBlockX() + dx, at.getBlockZ() + dz));
            }
        }
        return Natives.prey(realms);
    }

    void accept(Player p) {
        Quest q = offers.remove(p.getUniqueId());
        if (fighters.profile(p).quest() != null) {
            p.sendRichMessage("<red>Finish your quest first, or give up on it with <white>/rpg quest abandon<red>.");
        } else if (q == null) {
            p.sendRichMessage("<gray>Nobody has offered you anything. Talk to a guard in a city.");
        } else {
            fighters.profile(p).setQuest(q);
            p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
            p.sendRichMessage("<green>Quest taken: <white>" + q.task() + "<green>. <gray>See <white>/rpg quest<gray> any time.");
        }
    }

    void abandon(Player p) {
        boolean had = fighters.profile(p).quest() != null;
        fighters.profile(p).setQuest(null);
        p.sendRichMessage(had ? "<gray>You gave up on your quest." : "<gray>You have no quest.");
    }

    void show(Player p) {
        Quest q = fighters.profile(p).quest();
        if (q == null) {
            p.sendRichMessage("<gray>You have no quest. Talk to a guard in a city, or ask anyone there about <white>work<gray>.");
            return;
        }
        p.sendRichMessage("<gold>Quest from " + q.giver() + ": <white>" + q.task() + " <yellow>(" + q.done() + "/" + q.need() + ")");
        if (q.complete()) {
            p.sendRichMessage("<green>Done! <gray>Talk to anyone in a city to be paid.");
        } else {
            place(p, q).ifPresent(at -> p.sendRichMessage("<gray>The nearest is " + way(p.getLocation(), at) + "."));
        }
        p.sendRichMessage("<gray>Pays <yellow>" + Money.ofCopper(q.coins()) + "<gray> and <aqua>" + q.xp() + " xp<gray>.");
    }

    /** Notes something done that a quest may be about; returns how far along it is, or null if it isn't. */
    Component progress(Player p, Type what, String whom) {
        busy.put(p.getUniqueId(), System.currentTimeMillis());
        Quest q = fighters.profile(p).quest();
        Quest next = q == null ? null : q.after(what, whom).orElse(null);
        if (next == null) {
            return null;
        }
        fighters.profile(p).setQuest(next);
        if (next.complete()) {
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
            p.sendRichMessage("<green>Quest done: <white>" + next.task() + "<green>. Talk to anyone in a city to be paid.");
        }
        return Component.text("   quest " + next.done() + "/" + next.need(), NamedTextColor.GREEN);
    }

    private void pay(Player p, String name, Quest q) {
        fighters.profile(p).setQuest(null);
        paid.merge(p.getUniqueId(), 1, Integer::sum);
        fighters.profile(p).purse().deposit(Money.ofCopper(q.coins()));
        p.sendRichMessage("<yellow>" + name + ": <white>You did it! Here, you've earned this.");
        p.sendRichMessage("<gold>Quest complete: <yellow>" + Money.ofCopper(q.coins()) + "<gold> and <aqua>" + q.xp() + " xp<gold>.");
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
        fighters.train(p, fighters.mainSkill(p), q.xp());
    }

    /** Where to go for this quest, if it's about a place. */
    private Optional<Location> place(Player p, Quest q) {
        return switch (q.type()) {
            case HUNT -> Optional.empty();
            case LAIR -> lairs.nearest(p.getLocation(), k -> counts(k).equals(q.target()));
            case BOSS -> lairs.nearest(p.getLocation(), k -> k.boss().filter(b -> b.id().equals(q.target())).isPresent());
        };
    }

    /** The king's camp is a bandit camp too, and the great den a wolf den. */
    static String counts(LairKind kind) {
        return switch (kind) {
            case BANDIT_CAMP, KINGS_CAMP -> "bandit_camp";
            case WOLF_DEN, GREAT_DEN -> "wolf_den";
            default -> kind.id();
        };
    }

    /** E.g. "about 400 blocks to the north-east". */
    static String way(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        String[] names = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        int dir = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8);
        return "about " + Math.max(10, Math.round(Math.hypot(dx, dz) / 10) * 10) + " blocks to the " + names[dir];
    }

    /** Points everyone on such a quest the right way; run every second. */
    void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Quest q = fighters.profile(p).quest();
            if (q == null || q.complete() || q.type() == Type.HUNT || now - busy.getOrDefault(p.getUniqueId(), 0L) < 4000) {
                continue;
            }
            place(p, q).ifPresent(at -> {
                double dx = at.getX() - p.getLocation().getX();
                double dz = at.getZ() - p.getLocation().getZ();
                double turn = Math.toDegrees(Math.atan2(-dx, dz)) - p.getLocation().getYaw();
                p.sendActionBar(Component.text(ARROWS[Math.floorMod((int) Math.round(turn / 45), 8)] + " ", NamedTextColor.GOLD)
                        .append(Component.text(q.task() + ", " + Math.round(Math.hypot(dx, dz)) + " blocks", NamedTextColor.YELLOW)));
            });
        }
    }

    void forget(UUID player) {
        offers.remove(player);
        busy.remove(player);
    }
}
