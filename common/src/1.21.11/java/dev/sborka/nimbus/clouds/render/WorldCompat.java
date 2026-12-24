package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.ClientAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;

/** 1.21.11 made cloud height and sun angle environment attributes, read at the camera. */
final class WorldCompat {
    private WorldCompat() {}

    static float[] fogColor() {
        return FrameCapture.fogColor();
    }

    static float cloudHeight(ClientLevel level) {
        return ClientAccess.mainCamera(Minecraft.getInstance()).attributeProbe()
            .getValue(EnvironmentAttributes.CLOUD_HEIGHT, partialTick());
    }

    static float timeOfDay(ClientLevel level, float partialTick) {
        return ClientAccess.mainCamera(Minecraft.getInstance()).attributeProbe()
            .getValue(EnvironmentAttributes.SUN_ANGLE, partialTick) / 360.0f;
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }
}
