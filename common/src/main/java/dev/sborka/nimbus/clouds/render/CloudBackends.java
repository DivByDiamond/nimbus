package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.clouds.gl.GlCloudBackend;

/** Picks the backend of this Minecraft version; versions without raw OpenGL replace this class. */
final class CloudBackends {
    private CloudBackends() {}

    static CloudBackend create() {
        return new GlCloudBackend();
    }
}
