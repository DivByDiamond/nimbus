package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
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
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void nimbus$captureForIris(GraphicsResourceAllocator resourceAllocator, DeltaTracker deltaTracker,
                                       boolean renderOutline, Camera camera, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix, Matrix4f cullProjectionMatrix,
                                       GpuBufferSlice fog, Vector4f fogColor, boolean shouldRenderSky, CallbackInfo ci) {
        Vec3 cam = camera.position();
        CloudsClient.captureIrisAtLevel(viewMatrix, projectionMatrix,
            deltaTracker.getGameTimeDeltaPartialTick(false), cam.x, cam.y, cam.z);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nimbus$drawAfterIris(CallbackInfo ci) {
        CloudsClient.renderIrisCaptured();
    }
}
