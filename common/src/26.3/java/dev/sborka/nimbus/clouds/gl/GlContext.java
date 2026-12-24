package dev.sborka.nimbus.clouds.gl;

import com.mojang.blaze3d.systems.RenderSystem;

import org.lwjgl.opengl.GL11;
import org.lwjgl.sdl.SDLVideo;

/** 26.3 uses SDL for the window and still exposes DeviceInfo for the active backend. */
public final class GlContext {
    private GlContext() {}

    private static String backend() {
        var device = RenderSystem.tryGetDevice();
        return device == null ? null : device.getDeviceInfo().backendName();
    }

    static String unsupportedReason() {
        String backend = backend();
        if (backend != null && !backend.equals("OpenGL")) {
            return "Minecraft is using the " + backend + " graphics backend; the cloud renderer needs OpenGL";
        }
        return null;
    }

    static boolean current() {
        return unsupportedReason() == null && SDLVideo.SDL_GL_GetCurrentContext() != 0L;
    }

    static String version() {
        if (!current()) {
            return "not current";
        }
        String version = GL11.glGetString(GL11.GL_VERSION);
        return version == null ? "unknown" : version;
    }

    /** 26.3 renderpearl uses reversed depth: far is 0 and near is 1. */
    public static boolean reversedDepth() {
        return true;
    }
}
