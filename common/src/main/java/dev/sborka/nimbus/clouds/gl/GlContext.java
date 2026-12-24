package dev.sborka.nimbus.clouds.gl;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

/** Version hook for the graphics backend and current OpenGL context. */
public final class GlContext {
    private GlContext() {}

    /** Null when the active backend is OpenGL, else why raw OpenGL cannot draw. */
    static String unsupportedReason() {
        return null;
    }

    static boolean current() {
        return GLFW.glfwGetCurrentContext() != MemoryUtil.NULL;
    }

    static String version() {
        if (!current()) {
            return "not current";
        }
        String version = GL11.glGetString(GL11.GL_VERSION);
        return version == null ? "unknown" : version;
    }

    /** Versions with reversed depth (near = 1, far = 0) need the opposite depth test and clear value. */
    public static boolean reversedDepth() {
        return false;
    }
}
