package dev.sborka.nimbus;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import dev.sborka.nimbus.fog.FogConfig;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Nimbus — a standalone volumetric cloud generator for NeoForge 1.21.1. The mixin on
 * {@code LevelRenderer#renderClouds} replaces the vanilla flat clouds with generated cumulus, altocumulus and
 * cirrus bands. Extracted from the Terra Incognita modpack's Incognita mod.
 */
@Mod(Nimbus.MOD_ID)
public final class Nimbus {
    public static final String MOD_ID = "nimbus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public Nimbus(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, FogConfig.SPEC, "nimbus.toml");
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CloudsClient.register(modBus);
        }
    }
}
