package dev.sborka.nimbus;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

/** 26.2 moved the main target and camera accessors onto GameRenderer. */
public final class ClientAccess {
    private ClientAccess() {}

    public static RenderTarget mainTarget(Minecraft client) {
        return client.gameRenderer.mainRenderTarget();
    }

    public static Camera mainCamera(Minecraft client) {
        return client.gameRenderer.mainCamera();
    }
}
