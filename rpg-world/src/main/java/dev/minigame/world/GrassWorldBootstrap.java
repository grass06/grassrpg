package dev.minigame.world;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;

/**
 * Hands the server a small datapack from inside the jar before any world is made. It turns off those of
 * the game's own decorations we don't want: the lava lakes.
 */
public final class GrassWorldBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, event -> {
            try {
                URI pack = Objects.requireNonNull(getClass().getResource("/features"), "the datapack is missing from the jar").toURI();
                event.registrar().discoverPack(pack, "features", c -> c.autoEnableOnServerStart(true));
            } catch (URISyntaxException | IOException e) {
                throw new IllegalStateException("Could not hand over the datapack", e);
            }
        });
    }
}
