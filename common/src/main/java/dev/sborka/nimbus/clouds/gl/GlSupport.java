/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Based on Better Clouds by Qendolin (https://github.com/Qendolin/better-clouds), version 1.7.1.
 * Modified for Incognita (NeoForge 1.21.1, Mojang mappings, OpenGL 3.3 and 4.3 code paths).
 */

package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.clouds.config.CloudConfig;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

/**
 * Capability check for the cloud renderer. The modern path allocates its targets with immutable texture storage and
 * submits instances with base-instance draws; the legacy path re-points the instance attributes per draw. Both share
 * every shader. Since 1.21.5 the game asks for an OpenGL 3.2 context and some drivers give exactly that, so both paths
 * also accept the features as extensions.
 */
public final class GlSupport {
    /** The code path the renderer uses. */
    public enum Path {
        /** No usable OpenGL: no clouds. */
        NONE,
        /** OpenGL 3.3: classic texture allocation, attribute offsets per draw. */
        LEGACY,
        /** OpenGL 4.3: immutable texture storage, base-instance draws. */
        MODERN
    }

    private static Boolean modern;
    private static Boolean legacy;

    private GlSupport() {}

    /** Picks the best path the context supports. Must be called on the render thread with a current context. */
    public static Path path() {
        return choose(hasModern(), hasLegacy(), CloudConfig.forceLegacyPath());
    }

    /** Pure selection rule, separate from the GL queries. */
    public static Path choose(boolean gl43, boolean gl33, boolean forceLegacy) {
        if (gl43 && !(forceLegacy && gl33)) {
            return Path.MODERN;
        }
        return gl33 ? Path.LEGACY : Path.NONE;
    }

    public static boolean isSupported() {
        return path() != Path.NONE;
    }

    private static boolean hasModern() {
        ensureQueried();
        return modern != null && modern;
    }

    private static boolean hasLegacy() {
        ensureQueried();
        return legacy != null && legacy;
    }

    private static void ensureQueried() {
        if (modern == null && GlContext.current()) {
            GLCapabilities caps;
            try {
                caps = GL.getCapabilities();
            } catch (IllegalStateException e) {
                return;
            }
            legacy = caps.OpenGL33 || caps.OpenGL32 && caps.GL_ARB_instanced_arrays
                && caps.GL_ARB_explicit_attrib_location && caps.GL_ARB_shader_bit_encoding
                && caps.GL_ARB_timer_query;
            modern = legacy && (caps.OpenGL43 || caps.GL_ARB_texture_storage && caps.GL_ARB_base_instance);
        }
    }

    /** Null when raw OpenGL clouds can draw, else one line explaining why not. */
    static String unavailableReason() {
        String unsupported = GlContext.unsupportedReason();
        if (unsupported != null) {
            return unsupported;
        }
        if (path() != Path.NONE) {
            return null;
        }
        return "OpenGL 3.3 is not available, the context is " + GlContext.version();
    }
}
