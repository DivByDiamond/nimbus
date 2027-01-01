package dev.sborka.nimbus.clouds.gl;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.sborka.nimbus.ClientAccess;
import net.minecraft.client.Minecraft;

/**
 * The GL textures the clouds read from and draw into. The only part of the GL backend that depends on the game
 * version; versions without texture ids on {@link RenderTarget} replace this class.
 */
final class SceneTarget {
    private SceneTarget() {}

    /** Depth texture of the terrain. */
    static int sceneDepth(Minecraft client) {
        return ClientAccess.mainTarget(client).getDepthTextureId();
    }

    private static RenderTarget clouds(Minecraft client) {
        RenderTarget target = client.levelRenderer.getCloudsTarget();
        return target == null ? ClientAccess.mainTarget(client) : target;
    }

    /** Colour texture the composite draws into. */
    static int color(Minecraft client) {
        return clouds(client).getColorTextureId();
    }

    /** Depth texture that goes with {@link #color}. */
    static int depth(Minecraft client) {
        return clouds(client).getDepthTextureId();
    }

    static int width(Minecraft client) {
        return clouds(client).width;
    }

    static int height(Minecraft client) {
        return clouds(client).height;
    }

    /** GL id of a GPU texture object another mod hands out; there are no such objects on this version. */
    static int glId(Object texture) {
        return 0;
    }
}
