package dev.sborka.nimbus.clouds.render;

import net.minecraft.client.multiplayer.ClientLevel;

/** 1.21.6 moved the cloud height to the dimension type. */
final class WorldCompat {
    private WorldCompat() {}

    static float[] fogColor() {
        return FrameCapture.fogColor();
    }

    static float cloudHeight(ClientLevel level) {
        return level.dimensionType().cloudHeight().map(Integer::floatValue).orElse(Float.NaN);
    }

    /** Celestial angle 0..1, 0 is noon. */
    static float timeOfDay(ClientLevel level, float partialTick) {
        return level.getTimeOfDay(partialTick);
    }
}
