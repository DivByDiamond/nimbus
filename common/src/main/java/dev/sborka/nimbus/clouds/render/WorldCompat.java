package dev.sborka.nimbus.clouds.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;

/** Values of the world and the frame that the renderer reads differently between versions. */
final class WorldCompat {
    private WorldCompat() {}

    static float[] fogColor() {
        return RenderSystem.getShaderFogColor();
    }

    /** Height of the vanilla clouds, NaN in a dimension without them. */
    static float cloudHeight(ClientLevel level) {
        return level.effects().getCloudHeight();
    }

    /** Celestial angle 0..1, 0 is noon. */
    static float timeOfDay(ClientLevel level, float partialTick) {
        return level.getTimeOfDay(partialTick);
    }
}
