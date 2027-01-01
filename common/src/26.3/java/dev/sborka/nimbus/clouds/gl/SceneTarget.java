package dev.sborka.nimbus.clouds.gl;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import dev.sborka.nimbus.ClientAccess;
import net.minecraft.client.Minecraft;

/** 26.3 moved the render API to renderpearl and renders clouds straight into the main target. */
final class SceneTarget {
    private SceneTarget() {}

    static int sceneDepth(Minecraft client) {
        return id(ClientAccess.mainTarget(client).getDepthTexture());
    }

    static int color(Minecraft client) {
        return id(ClientAccess.mainTarget(client).getColorTexture());
    }

    static int depth(Minecraft client) {
        return id(ClientAccess.mainTarget(client).getDepthTexture());
    }

    static int width(Minecraft client) {
        return ClientAccess.mainTarget(client).width;
    }

    static int height(Minecraft client) {
        return ClientAccess.mainTarget(client).height;
    }

    /** GL id of a GPU texture object another mod hands out; 0 when it is not one. */
    static int glId(Object texture) {
        return texture instanceof GpuTexture gpu ? id(gpu) : 0;
    }

    private static int id(GpuTexture texture) {
        return ((GlTexture) unwrap(texture)).glId();
    }

    /** Reflection keeps this class free of NeoForge's optional texture wrapper types. */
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
