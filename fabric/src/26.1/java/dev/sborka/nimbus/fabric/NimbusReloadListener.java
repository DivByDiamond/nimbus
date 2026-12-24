package dev.sborka.nimbus.fabric;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Resource reload hook: invalidates the cloud renderer so shaders and GL objects rebuild. */
public final class NimbusReloadListener implements ResourceManagerReloadListener {
    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        CloudsClient.invalidate();
    }
}
