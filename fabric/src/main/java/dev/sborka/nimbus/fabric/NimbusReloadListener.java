package dev.sborka.nimbus.fabric;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.clouds.render.CloudsClient;

import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Resource reload hook: invalidates the cloud renderer so shaders and GL objects rebuild. */
public final class NimbusReloadListener implements IdentifiableResourceReloadListener, ResourceManagerReloadListener {
    private static final ResourceLocation ID = dev.sborka.nimbus.ResourceIds.of(Nimbus.MOD_ID, "clouds");

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        CloudsClient.invalidate();
    }
}
