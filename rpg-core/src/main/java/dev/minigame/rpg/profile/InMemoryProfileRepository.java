package dev.minigame.rpg.profile;

import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.skill.SkillSet;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A profile store that keeps everything in memory. Used by tests and as a fallback. It stores
 * deep copies on save and returns deep copies on find, so callers can never accidentally mutate
 * stored state through a stale reference — the same guarantee a real database gives.
 */
public final class InMemoryProfileRepository implements ProfileRepository {

    private final Map<UUID, PlayerProfile> store = new ConcurrentHashMap<>();

    @Override
    public Optional<PlayerProfile> find(UUID playerId) {
        return Optional.ofNullable(store.get(playerId)).map(InMemoryProfileRepository::copy);
    }

    @Override
    public void save(PlayerProfile profile) {
        store.put(profile.playerId(), copy(profile));
    }

    private static PlayerProfile copy(PlayerProfile p) {
        Purse purse = new Purse(p.purse().balance());
        SkillSet skills = new SkillSet(Map.copyOf(p.skills().view()));
        PlayerProfile copy = new PlayerProfile(p.playerId(), p.lastKnownName(), p.createdAt(), p.jobId(), purse, skills,
                p.dignity().score());
        copy.setCombatJobId(p.combatJobId());
        copy.setQuest(p.quest());
        return copy;
    }
}
