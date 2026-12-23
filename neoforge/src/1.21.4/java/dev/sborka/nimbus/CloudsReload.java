package dev.sborka.nimbus;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

/** NeoForge 1.21.4 reload event takes an explicit listener id. */
final class CloudsReload {
    private CloudsReload() {}

    static void register(IEventBus modBus) {
        modBus.addListener(CloudsReload::onAddClientReloadListeners);
    }

    private static void onAddClientReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(ResourceIds.of(Nimbus.MOD_ID, "clouds"),
            (ResourceManagerReloadListener) manager -> CloudsClient.invalidate());
    }
}
