package dev.minigame.rpg.life;

import dev.minigame.rpg.dialogue.NpcPersona;
import dev.minigame.rpg.reputation.DignityTier;
import dev.minigame.rpg.reputation.ReputationTier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Compiles an NPC's life — their family, what they're doing right now — and how they regard the
 * player into an {@link NpcPersona} context string. The dialogue layer feeds that to the model, so
 * the NPC naturally talks about their spouse, mentions they're busy at the forge, and warms or cools
 * depending on the traveller's reputation and dignity. Pure and null-tolerant: any piece of context
 * that isn't supplied is simply left out.
 */
public final class PersonaFactory {

    private PersonaFactory() {
    }

    public static NpcPersona build(NpcIdentity self, String personality, RelationshipGraph graph,
                                   Map<UUID, NpcIdentity> directory, DailyRoutine routine, Integer hour,
                                   ReputationTier standing, DignityTier dignity) {
        List<String> ctx = new ArrayList<>();
        ctx.add("You are " + self.age() + " years old.");

        if (graph != null && directory != null) {
            graph.spouseOf(self.id()).map(directory::get)
                    .ifPresent(sp -> { if (sp != null) ctx.add("Your spouse is " + sp.name() + "."); });
            List<String> kids = names(graph.childrenOf(self.id()), directory);
            if (!kids.isEmpty()) {
                ctx.add((kids.size() == 1 ? "Your child is " : "Your children are ") + list(kids) + ".");
            }
            List<String> rivals = names(graph.rivalsOf(self.id()), directory);
            if (!rivals.isEmpty()) {
                ctx.add("You have a bitter rivalry with " + list(rivals) + ".");
            }
            List<String> friends = names(graph.friendsOf(self.id()), directory);
            if (!friends.isEmpty()) {
                ctx.add("Your close friend is " + list(friends) + ".");
            }
        }

        if (routine != null && hour != null) {
            TimeBlock block = routine.activityAt(hour);
            ctx.add("Right now you are " + describe(block.activity()) + " at " + block.place() + ".");
        }

        if (standing != null) {
            ctx.add("The traveller you are speaking with is " + describeStanding(standing) + " around here.");
        }
        if (dignity != null) {
            ctx.add("They carry themselves " + describeDignity(dignity) + ".");
        }

        return new NpcPersona(self.name(), self.role(), personality, String.join(" ", ctx));
    }

    private static List<String> names(List<UUID> ids, Map<UUID, NpcIdentity> directory) {
        List<String> out = new ArrayList<>();
        for (UUID id : ids) {
            NpcIdentity i = directory.get(id);
            if (i != null) {
                out.add(i.name());
            }
        }
        return out;
    }

    private static String list(List<String> names) {
        if (names.size() == 1) {
            return names.get(0);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }

    private static String describe(Activity activity) {
        return switch (activity) {
            case WORK -> "hard at work";
            case EAT -> "having a meal";
            case SLEEP -> "weary and trying to rest";
            case SOCIALIZE -> "relaxing among friends";
            case HOME -> "at home";
            case WANDER -> "out and about";
        };
    }

    private static String describeStanding(ReputationTier tier) {
        return switch (tier) {
            case REVERED -> "revered";
            case TRUSTED -> "well trusted";
            case LIKED -> "well liked";
            case NEUTRAL -> "unknown to you";
            case HOSTILE -> "viewed with suspicion";
            case HATED -> "despised";
        };
    }

    private static String describeDignity(DignityTier tier) {
        return switch (tier) {
            case NOBLE -> "with the bearing of true nobility";
            case HONORED -> "honorably";
            case RESPECTED -> "respectably";
            case COMMON -> "like an ordinary soul";
            case DISGRACED -> "with the air of a scoundrel";
        };
    }
}
