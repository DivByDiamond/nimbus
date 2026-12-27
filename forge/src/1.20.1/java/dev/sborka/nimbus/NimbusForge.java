package dev.sborka.nimbus;

import dev.sborka.nimbus.config.ui.NimbusConfigScreen;
import dev.sborka.nimbus.fog.FogClient;
import dev.sborka.nimbus.fog.FogConfig;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/** Forge entry point: loads the config and registers the client hooks. */
@Mod(Nimbus.MOD_ID)
public final class NimbusForge {
    public NimbusForge() {
        try {
            FogConfig.load(FMLPaths.CONFIGDIR.get().resolve("nimbus.toml"));
        } catch (java.io.IOException e) {
            Nimbus.LOGGER.warn("Could not read nimbus.toml, using defaults", e);
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CloudsReload.register(FMLJavaModLoadingContext.get().getModEventBus());
            MinecraftForge.EVENT_BUS.register(FogClient.class);
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> new NimbusConfigScreen(parent)));
        }
    }
}
