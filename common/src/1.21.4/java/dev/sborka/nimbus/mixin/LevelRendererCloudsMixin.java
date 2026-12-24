package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
public abstract class LevelRendererCloudsMixin {
    /** 1.21.2 moved cloud drawing from LevelRenderer into the vanilla CloudRenderer. */
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void nimbus$renderClouds(int color, CloudStatus status, float cloudHeight, Matrix4f viewMatrix,
                                     Matrix4f projectionMatrix, Vec3 cameraPos, float ticks, CallbackInfo ci) {
        ci.cancel();
        if (CloudsClient.irisActive()) {
            CloudsClient.captureIris(viewMatrix, projectionMatrix, ticks - CloudsClient.levelTicks(), cameraPos.x,
                cameraPos.y, cameraPos.z);
            return;
        }
        CloudsClient.render(new PoseStack(), viewMatrix, projectionMatrix, ticks - CloudsClient.levelTicks(), cameraPos.x,
            cameraPos.y, cameraPos.z);
    }
}
