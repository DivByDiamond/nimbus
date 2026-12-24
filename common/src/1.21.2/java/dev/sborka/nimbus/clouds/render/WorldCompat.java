package dev.sborka.nimbus.clouds.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogParameters;

/** 1.21.2 replaced the standalone shader fog colour. */
final class WorldCompat {
    private WorldCompat() {}

    static float[] fogColor() {
        FogParameters fog = RenderSystem.getShaderFog();
        return new float[] {fog.red(), fog.green(), fog.blue()};
    }

    static float cloudHeight(ClientLevel level) {
        return level.effects().getCloudHeight();
    }

    /** Celestial angle 0..1, 0 is noon. */
    static float timeOfDay(ClientLevel level, float partialTick) {
        return level.getTimeOfDay(partialTick);
    }
}
