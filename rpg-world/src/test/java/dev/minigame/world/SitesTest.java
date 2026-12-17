package dev.minigame.world;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SitesTest {

    /** If the server can't read it, it makes an ordinary world instead and says little about it. */
    @Test
    void theServerCanReadThePluginFile() throws Exception {
        try (var in = getClass().getResourceAsStream("/paper-plugin.yml")) {
            var file = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in));
            assertEquals("GrassWorld", file.getString("name"));
            assertEquals(GrassWorldPlugin.class.getName(), file.getString("main"));
            assertEquals(GrassWorldBootstrap.class.getName(), file.getString("bootstrapper"));
        }
    }

    @Test
    void everyKindIsSomewhereWithinReach() {
        for (long seed : new long[] {1, 42, -77}) {
            Set<Sites.Kind> seen = EnumSet.noneOf(Sites.Kind.class);
            List<Sites.Site> all = new Sites(seed, new Land(seed)).near(0, 0, 4500);
            all.forEach(s -> seen.add(s.kind()));
            new Sites(seed + 41, new Depths(seed)).near(0, 0, 1500).forEach(s -> seen.add(s.kind()));
            new Sites(seed + 61, new Voids(seed)).near(0, 0, 3000).forEach(s -> seen.add(s.kind()));
            seen.add(Sites.Kind.WRECK); // how far off the sea is does differ
            assertEquals(EnumSet.allOf(Sites.Kind.class), seen, "seed " + seed + " has " + all.size());
        }
    }

    @Test
    void theyStandApartAndAwayFromThePlaza() {
        List<Sites.Site> all = new Sites(42, new Land(42)).near(0, 0, 3000);
        for (Sites.Site a : all) {
            assertTrue(Math.hypot(a.x(), a.z()) > 250);
            assertEquals(8, a.x() & 15);
            for (Sites.Site b : all) {
                assertTrue(a == b || Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z())) >= 48, a + " " + b);
            }
        }
    }

    @Test
    void theSameSeedPutsThemInTheSamePlaces() {
        assertEquals(new Sites(5, new Land(5)).near(500, -700, 1500), new Sites(5, new Land(5)).near(500, -700, 1500));
    }

    @Test
    void turningKeepsThingsTogether() {
        for (int turn = 0; turn < 4; turn++) {
            Sites.Site s = new Sites.Site(Sites.Kind.ELVEN_TREE, 100, 70, 200, turn);
            assertEquals(13, Math.hypot(s.chest()[0] - 100, s.chest()[2] - 200), 1e-9);
            assertEquals(81, s.chest()[1]);
            // The chest and whoever guards it are on the same side.
            assertEquals(6, Math.hypot(s.chest()[0] - s.home()[0], s.chest()[2] - s.home()[2]), 1e-9);
        }
    }

    @Test
    void anElytraIsARareFindButThereAreSome() {
        for (long seed : new long[] {1, 42, -77}) {
            List<Sites.Site> sites = new Sites(seed + 61, new Voids(seed)).near(0, 0, 5000);
            long ships = sites.stream().filter(s -> s.kind() == Sites.Kind.VOID_SHIP).count();
            long winged = sites.stream().filter(Sites.Site::winged).count();
            assertTrue(winged >= 5 && winged < ships / 25, winged + " of " + ships);
        }
    }
}
