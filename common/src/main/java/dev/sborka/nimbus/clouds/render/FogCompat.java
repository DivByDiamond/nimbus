package dev.sborka.nimbus.clouds.render;

import com.mojang.blaze3d.systems.RenderSystem;

/** Current fog colour for the composite; 1.21.2 replaced the standalone shader fog colour. */
final class FogCompat {
    private FogCompat() {}

    static float[] shaderFogColor() {
        return RenderSystem.getShaderFogColor();
    }
}
