package dev.sborka.nimbus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.extensions.IDimensionSpecialEffectsExtension;
import org.joml.Matrix4f;

/** NeoForge 1.20.5: the interface injection is not on the vanilla class in this compile setup. */
public final class PlatformHooks {
    private PlatformHooks() {}

    public static boolean customClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                       double camX, double camY, double camZ, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix) {
        if (level.effects() instanceof IDimensionSpecialEffectsExtension effects) {
            return effects.renderClouds(level, ticks, partialTick, poseStack, camX, camY, camZ, viewMatrix,
                projectionMatrix);
        }
        return false;
    }
}
