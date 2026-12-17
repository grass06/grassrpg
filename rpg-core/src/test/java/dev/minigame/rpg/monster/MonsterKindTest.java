package dev.minigame.rpg.monster;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MonsterKindTest {

    private static final Path PACK = Path.of("..", "resourcepack", "assets", "grassrpg");

    private static void model(String path) {
        assertTrue(Files.exists(PACK.resolve("items/" + path + ".json")), path);
        assertTrue(Files.exists(PACK.resolve("models/item/" + path + ".json")), path);
    }

    @Test
    void theResourcePackShipsEverythingMonstersWear() {
        for (MonsterKind k : MonsterKind.values()) {
            if (k.person()) {
                for (String skin : k.isBoss() ? List.of(k.body()) : List.of(k.body() + "_0", k.body() + "_1", k.body() + "_2")) {
                    assertTrue(Files.exists(PACK.resolve("textures/entity/monster/" + skin + ".png")), skin);
                }
            } else {
                Skeleton.of(k.body()).limbs().forEach(l -> model("beast/" + l.model()));
            }
            if (k.hat() != null) {
                model("hat/" + k.hat());
            }
            if (k.weapon() != null && Material.getMaterial(k.weapon()) == null) {
                model("weapon/" + k.weapon());
            }
        }
        assertTrue(Files.exists(PACK.resolve("items/empty.json")));
    }

    /** The game shows a purple and black cube for a model with any part reaching outside -16 to 32. */
    @Test
    void theGameAcceptsEveryModel() throws Exception {
        try (var files = Files.walk(PACK.resolve("models"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                var parts = com.google.gson.JsonParser.parseString(Files.readString(p)).getAsJsonObject().getAsJsonArray("elements");
                if (parts == null) {
                    continue;
                }
                for (var part : parts) {
                    for (String corner : List.of("from", "to")) {
                        for (var at : part.getAsJsonObject().getAsJsonArray(corner)) {
                            assertTrue(at.getAsDouble() >= -16 && at.getAsDouble() <= 32, p.getFileName() + " reaches to " + at);
                        }
                    }
                }
            }
        }
    }

    @Test
    void lootIsMadeOfRealItems() {
        Loot.CHEST.forEach(c -> assertNotNull(Material.getMaterial(c.item()), c.item()));
        for (MonsterKind k : MonsterKind.values()) {
            Loot.carried(k).forEach(c -> assertNotNull(Material.getMaterial(c.item()), c.item()));
        }
        for (int i = 0; i < 50; i++) {
            assertFalse(Loot.chest(1, false, new Random(i)).isEmpty());
        }
        assertTrue(Loot.chest(1, true, new Random(1)).stream().noneMatch(d -> d.item().startsWith("DIAMOND")), "no diamonds next to town");
    }

    @Test
    void aStandingBeastKeepsItsLimbsAtTheirHinges() {
        for (Skeleton.Limb l : Skeleton.WOLF.limbs()) {
            Skeleton.Pose p = Skeleton.pose(l, 0, 0, 0, 0);
            assertEquals(l.y(), p.at().y, 1e-6);
            assertEquals(0, p.turn().angle(), 1e-6);
        }
    }

    @Test
    void legsOppositeEachOtherSwingInStep() {
        var legs = Skeleton.WOLF.limbs().stream().filter(l -> l.part() == Skeleton.Part.LEG).toList();
        float a = Skeleton.pose(legs.get(0), 1, 1, 0, 0).turn().x;
        float b = Skeleton.pose(legs.get(1), 1, 1, 0, 0).turn().x;
        float c = Skeleton.pose(legs.get(3), 1, 1, 0, 0).turn().x;
        assertEquals(a, -b, 1e-5);
        assertEquals(a, c, 1e-5);
    }
}
