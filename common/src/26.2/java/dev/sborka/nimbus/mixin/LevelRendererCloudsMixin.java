package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
public abstract class LevelRendererCloudsMixin {
    /** 26.2 returns a copy of the model-view matrix instead of the live stack. */
    @Inject(
        method = "render(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nimbus$renderClouds(int color, CloudStatus status, float cloudHeight, int range, Vec3 cameraPos,
                                     long gameTime, float partialTick, CallbackInfo ci) {
        ci.cancel();
        if (CloudsClient.irisActive()) {
            CloudsClient.captureIris(RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()), partialTick,
                cameraPos.x, cameraPos.y, cameraPos.z);
            return;
        }
        CloudsClient.render(new PoseStack(), RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()),
            partialTick, cameraPos.x, cameraPos.y, cameraPos.z);
    }
}
