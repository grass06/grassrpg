package dev.minigame.world;

import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/** Puts up what {@link Sites} says stands in a chunk. */
class SitePopulator extends BlockPopulator {

    private final Sites sites;

    SitePopulator(Sites sites) {
        this.sites = sites;
    }

    @Override
    public void populate(WorldInfo world, Random random, int chunkX, int chunkZ, LimitedRegion region) {
        Sites.Site site = sites.inSquareOf(chunkX, chunkZ).orElse(null);
        if (site != null && site.x() >> 4 == chunkX && site.z() >> 4 == chunkZ) {
            Builders.build(site.kind(), new Works(region, site, new Random(Land.hash(world.getSeed() + 17, chunkX, chunkZ))));
        }
    }
}
