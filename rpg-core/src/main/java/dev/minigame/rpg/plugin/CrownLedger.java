package dev.minigame.rpg.plugin;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * What's remembered of the kingdoms that were always there, besides what every kingdom has: which of
 * their cities could never be built, which have fallen in the war that's on, whom they pay tribute to
 * and who has to leave them alone for now.
 */
final class CrownLedger {

    private final Path file;
    private final Logger log;
    private final Set<String> refused = new HashSet<>();
    /** By war, the cities that have fallen. */
    private final Map<UUID, Set<String>> fallen = new HashMap<>();
    private final Map<UUID, UUID> overlords = new HashMap<>();
    /** By overlord's vassal, when it last paid. */
    private final Map<UUID, Long> paid = new HashMap<>();
    /** By natural kingdom and foe, when they may go to war again. */
    private final Map<String, Long> rest = new HashMap<>();
    private boolean changed;

    CrownLedger(Path file, Logger log) {
        this.file = file;
        this.log = log;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file.toFile());
        refused.addAll(y.getStringList("refused"));
        each(y, "fallen", (war, at) -> fallen.put(UUID.fromString(war), new HashSet<>(y.getStringList(at))));
        each(y, "overlords", (vassal, at) -> overlords.put(UUID.fromString(vassal), UUID.fromString(y.getString(at))));
        each(y, "paid", (vassal, at) -> paid.put(UUID.fromString(vassal), y.getLong(at)));
        each(y, "rest", (pair, at) -> rest.put(pair, y.getLong(at)));
    }

    private void each(YamlConfiguration y, String section, java.util.function.BiConsumer<String, String> what) {
        ConfigurationSection s = y.getConfigurationSection(section);
        if (s == null) {
            return;
        }
        for (String key : s.getKeys(false)) {
            try {
                what.accept(key, section + "." + key);
            } catch (RuntimeException e) {
                log.warning("crowns.yml: skipped " + section + "." + key);
            }
        }
    }

    /** Writes it down if anything has changed; run every few seconds and when the server stops. */
    void save() {
        if (!changed) {
            return;
        }
        YamlConfiguration y = new YamlConfiguration();
        y.set("refused", refused.stream().sorted().toList());
        fallen.forEach((war, cities) -> y.set("fallen." + war, cities.stream().sorted().toList()));
        overlords.forEach((vassal, lord) -> y.set("overlords." + vassal, lord.toString()));
        paid.forEach((vassal, at) -> y.set("paid." + vassal, at));
        rest.forEach((pair, until) -> y.set("rest." + pair, until));
        try {
            y.save(file.toFile());
            changed = false;
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save crowns.yml", e);
        }
    }

    boolean refused(UUID kingdom, int city) {
        return refused.contains(kingdom + "/" + city);
    }

    void refuse(UUID kingdom, int city) {
        changed |= refused.add(kingdom + "/" + city);
    }

    boolean fallen(UUID war, String city) {
        return fallen.getOrDefault(war, Set.of()).contains(city);
    }

    int fallen(UUID war) {
        return fallen.getOrDefault(war, Set.of()).size();
    }

    void fall(UUID war, String city) {
        changed |= fallen.computeIfAbsent(war, w -> new HashSet<>()).add(city);
    }

    /** Forgets about a war that's over. */
    void over(UUID war) {
        changed |= fallen.remove(war) != null;
    }

    Optional<UUID> overlord(UUID vassal) {
        return Optional.ofNullable(overlords.get(vassal));
    }

    Map<UUID, UUID> overlords() {
        return Map.copyOf(overlords);
    }

    void submit(UUID vassal, UUID lord) {
        overlords.put(vassal, lord);
        paid.put(vassal, System.currentTimeMillis());
        changed = true;
    }

    void free(UUID vassal) {
        paid.remove(vassal);
        changed |= overlords.remove(vassal) != null;
    }

    long lastPaid(UUID vassal) {
        return paid.getOrDefault(vassal, 0L);
    }

    void paid(UUID vassal, long at) {
        paid.put(vassal, at);
        changed = true;
    }

    /** Milliseconds until these two may go to war again, 0 if they may. */
    long resting(UUID kingdom, UUID foe) {
        return Math.max(0, rest.getOrDefault(kingdom + "_" + foe, 0L) - System.currentTimeMillis());
    }

    void rest(UUID kingdom, UUID foe, long millis) {
        rest.values().removeIf(until -> until < System.currentTimeMillis());
        rest.put(kingdom + "_" + foe, System.currentTimeMillis() + millis);
        changed = true;
    }
}
