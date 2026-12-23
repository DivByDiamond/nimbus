package dev.sborka.nimbus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;

/** Loader-specific cloud hooks; the NeoForge module overrides this with its dimension cloud renderer hook. */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static boolean customClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                       double camX, double camY, double camZ, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix) {
        return false;
    }
}
