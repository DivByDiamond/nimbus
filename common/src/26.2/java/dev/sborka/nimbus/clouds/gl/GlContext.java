package dev.sborka.nimbus.clouds.gl;

import com.mojang.blaze3d.systems.RenderSystem;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

/** 26.2 adds a Vulkan backend; raw cloud GL only runs on the OpenGL backend. */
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
        return unsupportedReason() == null && GLFW.glfwGetCurrentContext() != MemoryUtil.NULL;
    }

    static String version() {
        if (!current()) {
            return "not current";
        }
        String version = GL11.glGetString(GL11.GL_VERSION);
        return version == null ? "unknown" : version;
    }

    /** 26.2 blaze3d uses reversed depth with ARB_clip_control (near = 1, far = 0). */
    public static boolean reversedDepth() {
        return true;
    }
}
