package dev.sborka.nimbus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;

/**
 * A dimension with its own clouds needs no check here: the vanilla CloudRenderer, which the mixin targets, only runs
 * when the dimension declined to draw them.
 */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static boolean customClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                       double camX, double camY, double camZ, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix) {
        return false;
    }
}
