package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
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
                                       boolean renderOutline, CameraRenderState cameraState,
                                       Matrix4fc modelViewMatrix, GpuBufferSlice terrainFog, Vector4f fogColor,
                                       boolean shouldRenderSky, ChunkSectionsToRender chunkSectionsToRender,
                                       CallbackInfo ci) {
        CloudsClient.captureIrisAtLevel(new Matrix4f(modelViewMatrix),
            FrameCapture.projection(RenderSystem.getProjectionMatrixBuffer()),
            deltaTracker.getGameTimeDeltaPartialTick(false),
            cameraState.pos.x, cameraState.pos.y, cameraState.pos.z);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nimbus$drawAfterIris(CallbackInfo ci) {
        CloudsClient.renderIrisCaptured();
    }
}
