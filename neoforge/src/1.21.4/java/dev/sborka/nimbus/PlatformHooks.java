package dev.sborka.nimbus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;

/** NeoForge 1.21.3+ dimension cloud hook no longer takes a PoseStack. */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static boolean customClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                       double camX, double camY, double camZ, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix) {
        return level.effects().renderClouds(level, ticks, partialTick, camX, camY, camZ, viewMatrix,
            projectionMatrix);
    }
}
