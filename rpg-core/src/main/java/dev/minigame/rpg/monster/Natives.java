package dev.minigame.rpg.monster;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Who lives in which part of the world. Realms go by the names GrassWorld gives them; "" is anywhere else. */
public final class Natives {

    /** Big loners aren't met below this level. */
    static final int LONER_LEVEL = 6;

    /** Kinds that go about together; whoever comes first is the most common. */
    private record Party(int weight, MonsterKind... kinds) {
        boolean loner() {
            return kinds[0].mind() == MonsterKind.Mind.GOLEM;
        }
    }

    private Natives() {
    }

    private static List<Party> parties(String realm) {
        return switch (realm) {
            case "ELDERWOOD" -> List.of(new Party(1, MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER));
            case "DUNES" -> List.of(new Party(3, MonsterKind.SAND_RAIDER), new Party(3, MonsterKind.SCORPION), new Party(2, MonsterKind.MUMMY));
            case "MISTFEN" -> List.of(new Party(3, MonsterKind.MIRE_WALKER), new Party(2, MonsterKind.BOG_WITCH, MonsterKind.MIRE_WALKER));
            case "JUNGLE" -> List.of(new Party(4, MonsterKind.JUNGLE_HUNTER, MonsterKind.JUNGLE_DARTER), new Party(3, MonsterKind.PANTHER));
            case "SKYLANDS" -> List.of(new Party(1, MonsterKind.SKY_REAVER));
            case "FROSTSPIRE" -> List.of(new Party(3, MonsterKind.FROST_RAIDER), new Party(3, MonsterKind.ICE_WOLF), new Party(2, MonsterKind.YETI));
            case "FROSTPINE" -> List.of(new Party(3, MonsterKind.ICE_WOLF), new Party(2, MonsterKind.FROST_RAIDER), new Party(1, MonsterKind.YETI));
            case "ASHLANDS", "CINDERFIELDS" -> List.of(new Party(4, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE), new Party(2, MonsterKind.MAGMA_GOLEM));
            case "GLOOMWOOD", "SOULVALE", "WARPWOOD" -> List.of(new Party(1, MonsterKind.HOLLOW));
            case "REDROCK" -> List.of(new Party(4, MonsterKind.OUTLAW, MonsterKind.OUTLAW_BOWMAN), new Party(2, MonsterKind.SCORPION));
            case "VELD" -> List.of(new Party(4, MonsterKind.HYENA), new Party(1, MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER));
            case "HIGHLANDS" -> List.of(new Party(2, MonsterKind.ROCK_TROLL), new Party(2, MonsterKind.DIRE_WOLF),
                    new Party(1, MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER));
            case "CRIMSONWOOD" -> List.of(new Party(1, MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE));
            case "BLACKDELTA" -> List.of(new Party(1, MonsterKind.MAGMA_GOLEM), new Party(1, MonsterKind.CINDER_MAGE, MonsterKind.EMBER_CULTIST));
            case "CHORUSGARDENS", "DUSKFLATS", "SHARDS", "CRYSTALREACH" -> List.of(new Party(1, MonsterKind.VOID_KNIGHT));
            default -> List.of();
        };
    }

    /** True if this realm has monsters of its own. */
    public static boolean any(String realm) {
        return !parties(realm).isEmpty();
    }

    /** Everybody who roams a realm. */
    public static List<MonsterKind> of(String realm) {
        return parties(realm).stream().flatMap(p -> List.of(p.kinds).stream()).distinct().toList();
    }

    /** What can be hunted in these realms that isn't met everywhere. */
    public static List<String> prey(Iterable<String> realms) {
        Set<String> out = new TreeSet<>();
        for (String realm : realms) {
            for (MonsterKind k : of(realm)) {
                if (!k.prey().equals("bandit") && !k.prey().equals("dire_wolf") && k.mind() != MonsterKind.Mind.GOLEM) {
                    out.add(k.prey());
                }
            }
        }
        return List.copyOf(out);
    }

    /** A few who might be met together here, or nobody if the realm has none of its own. */
    public static List<MonsterKind> band(String realm, int level, Random r) {
        List<Party> all = parties(realm).stream().filter(p -> !p.loner() || level >= LONER_LEVEL).toList();
        if (all.isEmpty()) {
            return List.of();
        }
        int left = r.nextInt(all.stream().mapToInt(Party::weight).sum());
        Party party = all.get(0);
        for (Party p : all) {
            party = p;
            if ((left -= p.weight) < 0) {
                break;
            }
        }
        List<MonsterKind> out = new ArrayList<>();
        out.add(party.kinds[0]);
        for (int i = party.loner() ? 0 : 1 + r.nextInt(2); i > 0; i--) {
            out.add(party.kinds[r.nextInt(party.kinds.length)]);
        }
        return out;
    }

    /** Who a camp in this realm belongs to: those who fight up close, those who shoot, and the big one (or null). */
    static MonsterKind[] camp(String realm) {
        return switch (realm) {
            case "DUNES" -> new MonsterKind[] {MonsterKind.SAND_RAIDER, MonsterKind.BANDIT_ARCHER, MonsterKind.BRUTE};
            case "REDROCK" -> new MonsterKind[] {MonsterKind.OUTLAW, MonsterKind.OUTLAW_BOWMAN, MonsterKind.BRUTE};
            case "FROSTSPIRE", "FROSTPINE" -> new MonsterKind[] {MonsterKind.FROST_RAIDER, MonsterKind.BANDIT_ARCHER, MonsterKind.YETI};
            case "JUNGLE" -> new MonsterKind[] {MonsterKind.JUNGLE_HUNTER, MonsterKind.JUNGLE_DARTER, MonsterKind.BRUTE};
            case "ASHLANDS" -> new MonsterKind[] {MonsterKind.EMBER_CULTIST, MonsterKind.CINDER_MAGE, MonsterKind.MAGMA_GOLEM};
            default -> new MonsterKind[] {MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER, MonsterKind.BRUTE};
        };
    }

    /** Which beasts have their den here. */
    static MonsterKind den(String realm) {
        return switch (realm) {
            case "DUNES", "REDROCK", "ASHLANDS" -> MonsterKind.SCORPION;
            case "FROSTSPIRE", "FROSTPINE" -> MonsterKind.ICE_WOLF;
            case "JUNGLE" -> MonsterKind.PANTHER;
            case "VELD" -> MonsterKind.HYENA;
            default -> MonsterKind.DIRE_WOLF;
        };
    }
}
