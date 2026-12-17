package dev.minigame.rpg.plugin;

import dev.minigame.rpg.kingdom.City;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.kingdom.WarService;
import dev.minigame.rpg.kingdom.WarState;
import dev.minigame.rpg.worldgen.CityLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tells players which city they've come to. */
final class Arrivals {

    /** How often {@link #tick} should run. */
    static final int PERIOD = 20;
    /** No city reaches further than this from its middle. */
    private static final int FURTHEST = 160;
    private static final Title.Times TIMES = Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(3), Duration.ofMillis(800));

    private final KingdomService kingdoms;
    private final WarService wars;
    private final CrownLedger ledger;
    /** The city each player is in, or "". */
    private final Map<UUID, String> in = new HashMap<>();

    Arrivals(KingdomService kingdoms, WarService wars, CrownLedger ledger) {
        this.kingdoms = kingdoms;
        this.wars = wars;
        this.ledger = ledger;
    }

    void tick() {
        in.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            String was = in.getOrDefault(p.getUniqueId(), "");
            String now = "";
            for (Kingdom k : kingdoms.all()) {
                for (City c : k.cities()) {
                    String key = k.id() + "/" + c.name();
                    // It takes a few steps more to leave than to arrive, so nobody is welcomed twice at the gate.
                    if (within(p.getLocation(), k, c, key.equals(was) ? 12 : -2)) {
                        now = key;
                        if (!key.equals(was)) {
                            welcome(p, k, c);
                        }
                    }
                }
            }
            in.put(p.getUniqueId(), now);
        }
    }

    private static boolean within(Location at, Kingdom k, City c, int margin) {
        double dx = Math.abs(at.getX() - c.x());
        double dz = Math.abs(at.getZ() - c.z());
        if (dx > FURTHEST || dz > FURTHEST || !at.getWorld().getName().equals(c.world())) {
            return false; // without working out its whole map
        }
        CityLayout layout = CityWorks.layout(k, c);
        return dx <= layout.reachX(c.level()) + margin && dz <= layout.reachZ(c.level()) + margin && at.getY() > c.y() - 16;
    }

    private void welcome(Player p, Kingdom k, City c) {
        boolean capital = k.capital().filter(cap -> cap.name().equals(c.name())).isPresent();
        String what = capital ? "Capital of the kingdom of " + k.name()
                : (c.level() >= CityLayout.WALL_LEVEL ? "A city" : c.level() >= 3 ? "A town" : "A village") + " in the kingdom of " + k.name();
        boolean war = kingdoms.kingdomOf(p.getUniqueId()).flatMap(mine -> wars.ongoingWarBetween(mine.id(), k.id()))
                .filter(w -> w.state() == WarState.ACTIVE && !ledger.fallen(w.id(), c.name())).isPresent();
        p.showTitle(Title.title(Component.text(c.name(), war ? NamedTextColor.RED : NamedTextColor.GOLD),
                Component.text(war ? what + ", your enemy" : what, NamedTextColor.GRAY), TIMES));
    }
}
