package dev.minigame.rpg.monster;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.quest.Quest;
import dev.minigame.rpg.quest.QuestBoard;
import dev.minigame.world.Realm;
import dev.minigame.world.Sites;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class NativesTest {

    /** Realms where only the usual bandits and wolves are about, or nobody at all. */
    private static final Set<Realm> MILD = EnumSet.of(Realm.HEARTLANDS, Realm.GREENWOOD, Realm.BLOOMVALE, Realm.LAKELANDS, Realm.SEA, Realm.VOIDHEART);

    @Test
    void everyHarshRealmHasMonstersOfItsOwn() {
        for (Realm r : Realm.values()) {
            assertEquals(!MILD.contains(r), Natives.any(r.name()), r.name());
        }
        assertFalse(Natives.any(""));
        assertEquals(List.of(MonsterKind.ELF_BLADE, MonsterKind.ELF_ARCHER), Natives.of("ELDERWOOD"));
    }

    @Test
    void everyMonsterLivesSomewhere() {
        Set<MonsterKind> met = EnumSet.of(MonsterKind.BANDIT, MonsterKind.BANDIT_ARCHER, MonsterKind.BRUTE, MonsterKind.DIRE_WOLF);
        met.addAll(EnumSet.range(MonsterKind.SOLDIER, MonsterKind.KNIGHT)); // in the cities of other kingdoms
        met.addAll(EnumSet.range(MonsterKind.CAPTAIN, MonsterKind.CROWNED_HEAD));
        for (Realm r : Realm.values()) {
            met.addAll(Natives.of(r.name()));
        }
        for (LairKind k : LairKind.values()) {
            k.boss().ifPresent(met::add);
        }
        assertEquals(EnumSet.allOf(MonsterKind.class), met);
    }

    @Test
    void bigOnesGoAloneAndNotNearTown() {
        for (int i = 0; i < 500; i++) {
            List<MonsterKind> band = Natives.band("FROSTSPIRE", 30, new Random(i));
            assertTrue(!band.contains(MonsterKind.YETI) || band.size() == 1);
            assertFalse(Natives.band("FROSTSPIRE", 2, new Random(i)).contains(MonsterKind.YETI));
        }
    }

    @Test
    void everybodyKnowsTheBuildingTheyLiveIn() {
        Set<String> buildings = new TreeSet<>();
        for (Sites.Kind k : Sites.Kind.values()) {
            buildings.add(k.name());
        }
        for (LairKind k : LairKind.values()) {
            assertEquals(k.building(), buildings.contains(k.name()), k.name());
        }
    }

    @Test
    void workIsAboutWhatIsNear() {
        Set<String> tasks = new TreeSet<>();
        for (int seed = 0; seed < 400; seed++) {
            tasks.add(QuestBoard.offer(seed, 20, "A", Natives.prey(List.of("ELDERWOOD", "VELD")), List.of(LairKind.ELVEN_TREE, LairKind.ELVEN_COURT)).task()
                    .replaceAll("\\d+ ", ""));
        }
        assertTrue(tasks.containsAll(List.of("Slay elves", "Slay hyenas", "Clear out an elven tree", "Slay Sylwen, Queen of Elderwood")), tasks.toString());
        assertEquals("Clear out a bandit camp", new Quest(Quest.Type.LAIR, "bandit_camp", 1, 0, 1, 1, 1, "A").task());
    }
}
