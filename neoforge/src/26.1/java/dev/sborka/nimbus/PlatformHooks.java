package dev.sborka.nimbus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;

/** 26.1 custom cloud renderers run before the vanilla CloudRenderer that the mixin targets. */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static boolean customClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                       double camX, double camY, double camZ, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix) {
        return false;
    }
}
