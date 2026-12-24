package dev.sborka.nimbus.fabric;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.fog.FogConfig;
import dev.sborka.nimbus.fog.FogHooks;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.packs.PackType;

/** Fabric client entry point: config, reload hook and the fog tick/disconnect events. */
public final class NimbusFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        try {
            FogConfig.load(FabricLoader.getInstance().getConfigDir().resolve("nimbus.toml"));
        } catch (java.io.IOException e) {
            Nimbus.LOGGER.warn("Could not read nimbus.toml, using defaults", e);
        }
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
            dev.sborka.nimbus.ResourceIds.of(Nimbus.MOD_ID, "clouds"), new NimbusReloadListener());
        ClientTickEvents.END_CLIENT_TICK.register(client -> FogHooks.tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> FogHooks.reset());
    }
}
