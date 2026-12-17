package dev.minigame.rpg.quest;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.MonsterKind;

import java.util.Objects;
import java.util.Optional;

/**
 * Work taken on from a townsperson: hunt so many of something, clear out a lair, or slay a boss.
 *
 * @param target what to hunt ({@code zombie}, {@code bandit}...), the kind of lair, or the boss
 * @param level  how tough the work was judged to be when it was offered
 * @param coins  copper paid when it's reported done
 * @param xp     combat XP earned when it's reported done
 * @param giver  who asked for it
 */
public record Quest(Type type, String target, int need, int done, int level, long coins, long xp, String giver) {

    public enum Type { HUNT, LAIR, BOSS }

    public Quest {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(target, "target");
        giver = giver.replace('|', ' ');
        if (need < 1 || done < 0) {
            throw new IllegalArgumentException("bad count: " + done + "/" + need);
        }
    }

    public boolean complete() {
        return done >= need;
    }

    /** This quest with one more done, if {@code whom} is what it's about. */
    public Optional<Quest> after(Type what, String whom) {
        if (complete() || what != type || !whom.equals(target)) {
            return Optional.empty();
        }
        return Optional.of(new Quest(type, target, need, done + 1, level, coins, xp, giver));
    }

    /** For storage; read back with {@link #parse}. */
    public String text() {
        return String.join("|", type.name(), target, "" + need, "" + done, "" + level, "" + coins, "" + xp, giver);
    }

    /** Reads a stored quest; one that can't be read is as good as none. */
    public static Optional<Quest> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String[] p = text.split("\\|", 8);
        try {
            return Optional.of(new Quest(Type.valueOf(p[0]), p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    Integer.parseInt(p[4]), Long.parseLong(p[5]), Long.parseLong(p[6]), p[7]));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return Optional.empty();
        }
    }

    /** What there is to do, e.g. "Slay 8 skeletons". */
    public String task() {
        return switch (type) {
            case HUNT -> "Slay " + need + " " + switch (target) {
                case "zombie" -> "zombies";
                case "skeleton" -> "skeletons";
                case "spider" -> "spiders";
                case "creeper" -> "creepers";
                case "bandit" -> "bandits";
                case "dire_wolf" -> "dire wolves";
                case "elf" -> "elves";
                case "mummy" -> "mummies";
                case "bog_witch" -> "bog witches";
                case "hollow" -> "hollow ones";
                case "ice_wolf" -> "ice wolves";
                default -> target.replace('_', ' ') + "s";
            };
            case LAIR -> "Clear out " + LairKind.byId(target).map(LairKind::mention).orElse("a bandit camp");
            case BOSS -> "Slay " + MonsterKind.byId(target).map(MonsterKind::displayName).orElse(target);
        };
    }
}
