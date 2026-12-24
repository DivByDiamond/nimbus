package dev.sborka.nimbus;

import dev.sborka.nimbus.config.ui.NimbusConfigScreen;
import dev.sborka.nimbus.fog.FogConfig;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** NeoForge entry point: loads the config and registers the client resource reload hook. */
@Mod(Nimbus.MOD_ID)
public final class NimbusNeoForge {
    public NimbusNeoForge(IEventBus modBus, ModContainer container) {
        try {
            FogConfig.load(FMLPaths.CONFIGDIR.get().resolve("nimbus.toml"));
        } catch (java.io.IOException e) {
            Nimbus.LOGGER.warn("Could not read nimbus.toml, using defaults", e);
        }
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            CloudsReload.register(modBus);
            container.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (owner, parent) -> new NimbusConfigScreen(parent));
        }
    }
}
