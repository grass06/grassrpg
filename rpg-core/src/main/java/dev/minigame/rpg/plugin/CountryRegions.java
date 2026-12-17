package dev.minigame.rpg.plugin;

import dev.minigame.rpg.monster.LairMap.LairKind;
import dev.minigame.rpg.monster.Regions;
import dev.minigame.world.Country;
import org.bukkit.Server;
import org.bukkit.World;

import java.util.List;

/** Asks the GrassWorld plugin. Only touched when that's installed, since its classes are needed. */
final class CountryRegions implements Regions {

    private final Country country;

    private CountryRegions(Country country) {
        this.country = country;
    }

    /** GrassWorld's regions, or {@link #NONE} if it isn't running. */
    static Regions find(Server server) {
        try {
            Country c = server.getPluginManager().isPluginEnabled("GrassWorld") ? server.getServicesManager().load(Country.class) : null;
            return c == null ? NONE : new CountryRegions(c);
        } catch (LinkageError e) {
            server.getLogger().warning("This GrassWorld can't tell GrassRPG about the land (" + e + "); is it an old one?");
            return NONE;
        }
    }

    @Override
    public String realm(World world, int x, int z) {
        return country.realm(world, x, z).orElse("");
    }

    @Override
    public List<Abode> abodes(World world, int x, int z, int range) {
        return country.places(world, x, z, range).stream().filter(p -> p.chest() != null).flatMap(p -> LairKind.ofBuilding(p.kind()).stream()
                .map(k -> new Abode(k, p.at(), p.home(), p.chest()))).toList();
    }

    @Override
    public boolean built(World world, int x, int z, int range) {
        return !country.places(world, x, z, range).isEmpty();
    }
}
