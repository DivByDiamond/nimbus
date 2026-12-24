package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CloudRenderer.class)
public abstract class LevelRendererCloudsMixin {
    /** 26.3 moved the geometry prep out of render so the Vulkan backend can prepare offscreen targets before the main pass. */
    @Inject(
        method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
        at = @At("HEAD")
    )
    private void nimbus$prepareClouds(int color, CloudStatus status, float cloudHeight, int range, Vec3 cameraPos,
                                      long gameTime, float partialTick, CallbackInfo ci) {
        if (CloudsClient.irisActive()) {
            return;
        }
        CloudsClient.prepare(new PoseStack(), RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()),
            partialTick, cameraPos.x, cameraPos.y, cameraPos.z);
    }

    /** 26.3 splits cloud rendering into prepare and render; composite a prepared Vulkan frame in the classic pass. */
    @Inject(
        method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nimbus$renderClouds(CloudStatus status, RenderPass renderPass, CallbackInfo ci) {
        ci.cancel();
        Minecraft client = Minecraft.getInstance();
        Vec3 cameraPos = client.gameRenderer.mainCamera().position();
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (CloudsClient.irisActive()) {
            CloudsClient.captureIris(RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()), partialTick,
                cameraPos.x, cameraPos.y, cameraPos.z);
            return;
        }
        if (CloudsClient.composite(renderPass)) {
            return;
        }
        CloudsClient.render(new PoseStack(), RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()),
            partialTick, cameraPos.x, cameraPos.y, cameraPos.z);
    }

    /**
     * The improved-transparency path draws translucent geometry into OIT targets and composites them at the end.
     * On the accumulate stage the OIT passes are closed, so the Vulkan backend can render its own passes and
     * composite into the main target with the real terrain depth before the OIT composite.
     */
    @Inject(
        method = "renderOit(Lnet/minecraft/client/CloudStatus;Lnet/minecraft/client/renderer/oit/OitStage;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lnet/minecraft/client/renderer/oit/OitRenderPassProvider$Parameters;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nimbus$renderCloudsOit(CloudStatus status, net.minecraft.client.renderer.oit.OitStage stage,
                                       com.mojang.renderpearl.api.textures.GpuTextureView depth,
                                       net.minecraft.client.renderer.oit.OitRenderPassProvider.Parameters params,
                                       CallbackInfo ci) {
        ci.cancel();
        if (stage != net.minecraft.client.renderer.oit.OitStage.ACCUMULATE || status == CloudStatus.OFF) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        Vec3 cameraPos = client.gameRenderer.mainCamera().position();
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (CloudsClient.irisActive()) {
            CloudsClient.captureIris(RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()), partialTick,
                cameraPos.x, cameraPos.y, cameraPos.z);
            return;
        }
        CloudsClient.renderDirect(new PoseStack(), RenderSystem.getModelViewMatrixCopy(), FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()),
            partialTick, cameraPos.x, cameraPos.y, cameraPos.z);
    }
}
