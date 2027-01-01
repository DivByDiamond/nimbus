package dev.sborka.nimbus.clouds.gl;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.sborka.nimbus.ClientAccess;
import net.minecraft.client.Minecraft;

/** 26.2 renames the cloud target getter and moves the main target onto GameRenderer. */
final class SceneTarget {
    private SceneTarget() {}

    static int sceneDepth(Minecraft client) {
        return id(ClientAccess.mainTarget(client).getDepthTexture());
    }

    private static RenderTarget clouds(Minecraft client) {
        RenderTarget target = client.levelRenderer.cloudsTarget();
        return target == null ? ClientAccess.mainTarget(client) : target;
    }

    static int color(Minecraft client) {
        return id(clouds(client).getColorTexture());
    }

    static int depth(Minecraft client) {
        return id(clouds(client).getDepthTexture());
    }

    static int width(Minecraft client) {
        return clouds(client).width;
    }

    static int height(Minecraft client) {
        return clouds(client).height;
    }

    /** GL id of a GPU texture object another mod hands out; 0 when it is not one. */
    static int glId(Object texture) {
        return texture instanceof GpuTexture gpu ? id(gpu) : 0;
    }

    private static int id(GpuTexture texture) {
        return ((GlTexture) unwrap(texture)).glId();
    }

    /**
     * NeoForge can wrap textures in a validating proxy, on by default in development. Reflection keeps this
     * class free of loader types.
     */
    private static GpuTexture unwrap(GpuTexture texture) {
        while (!(texture instanceof GlTexture)) {
            try {
                texture = (GpuTexture) texture.getClass().getMethod("getRealTexture").invoke(texture);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Not an OpenGL texture: " + texture.getClass().getName(), e);
            }
        }
        return texture;
    }
}
