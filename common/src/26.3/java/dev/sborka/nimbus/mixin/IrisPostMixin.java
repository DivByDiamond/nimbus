package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iris renders the level through its own pipeline; draw the clouds after its final pass. */
@Mixin(LevelRenderer.class)
public abstract class IrisPostMixin {
    /** With clouds=off Iris skips the vanilla cloud pass; capture the same frame from the level render. */
    @Inject(method = "render", at = @At("HEAD"))
    private void nimbus$captureForIris(GraphicsResourceAllocator resourceAllocator, boolean renderOutline,
                                       CameraRenderState cameraState, GpuBufferSlice terrainFog, Vector4f fogColor,
                                       boolean shouldRenderSky, boolean consistentDepthRequired, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        Vec3 cam = client.gameRenderer.mainCamera().position();
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CloudsClient.captureIrisAtLevel(new Matrix4f(cameraState.viewRotationMatrix),
            FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()), partialTick, cam.x, cam.y, cam.z);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void nimbus$drawAfterIris(CallbackInfo ci) {
        CloudsClient.renderIrisCaptured();
    }
}
