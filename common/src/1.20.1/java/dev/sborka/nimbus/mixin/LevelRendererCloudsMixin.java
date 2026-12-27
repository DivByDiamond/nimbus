package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererCloudsMixin {
    /**
     * 1.20.1 passes the view matrix in the pose stack and only the projection separately.
     * The vanilla clouds never render: this always cancels and draws the Nimbus clouds instead.
     */
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void nimbus$renderClouds(PoseStack poseStack, Matrix4f projectionMatrix, float partialTick,
                                     double camX, double camY, double camZ, CallbackInfo ci) {
        ci.cancel();
        Matrix4f viewMatrix = poseStack.last().pose();
        if (CloudsClient.irisActive()) {
            CloudsClient.captureIris(viewMatrix, projectionMatrix, partialTick, camX, camY, camZ);
            return;
        }
        CloudsClient.render(poseStack, viewMatrix, projectionMatrix, partialTick, camX, camY, camZ);
    }
}
