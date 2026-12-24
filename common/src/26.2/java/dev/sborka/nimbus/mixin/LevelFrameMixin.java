package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelFrameMixin {
    @Inject(
        method = "render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
        at = @At("HEAD")
    )
    private void nimbus$captureFog(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean blockOutline,
                                   CameraRenderState cameraState, Matrix4fc modelViewMatrix, GpuBufferSlice fog,
                                   Vector4f fogColor, boolean sky, CallbackInfo ci) {
        FrameCapture.captureFog(fogColor);
    }
}
