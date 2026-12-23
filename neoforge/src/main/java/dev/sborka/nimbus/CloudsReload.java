package dev.sborka.nimbus;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** NeoForge client resource reload hook, registered on the mod bus. */
final class CloudsReload {
    private CloudsReload() {}

    static void register(IEventBus modBus) {
        modBus.addListener(CloudsReload::onRegisterReloadListeners);
    }

    private static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> CloudsClient.invalidate());
    }
}
