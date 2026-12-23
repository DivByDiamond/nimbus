package dev.sborka.nimbus.clouds.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.FogParameters;

/** Current fog colour for the composite; 1.21.2 replaced the standalone shader fog colour. */
final class FogCompat {
    private FogCompat() {}

    static float[] shaderFogColor() {
        FogParameters fog = RenderSystem.getShaderFog();
        return new float[] {fog.red(), fog.green(), fog.blue()};
    }
}
