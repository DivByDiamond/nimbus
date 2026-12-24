package dev.sborka.nimbus.clouds.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sborka.nimbus.clouds.gl.GlCloudBackend;
import dev.sborka.nimbus.clouds.gpu.GpuCloudBackend;

/** 26.2 replaces the raw OpenGL path with the game's GPU API when Minecraft runs on Vulkan. */
final class CloudBackends {
    private CloudBackends() {}

    static CloudBackend create() {
        var device = RenderSystem.tryGetDevice();
        if (device != null && "Vulkan".equalsIgnoreCase(device.getDeviceInfo().backendName())) {
            return new GpuCloudBackend();
        }
        return new GlCloudBackend();
    }
}
