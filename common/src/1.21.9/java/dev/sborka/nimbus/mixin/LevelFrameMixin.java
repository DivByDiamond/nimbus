package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelFrameMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void nimbus$capture(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean blockOutline,
                                Camera camera, Matrix4f viewMatrix, Matrix4f projectionMatrix, Matrix4f cullProjection,
                                GpuBufferSlice fog,
                                Vector4f fogColor, boolean sky, CallbackInfo ci) {
        FrameCapture.capture(projectionMatrix, fogColor);
    }
}
