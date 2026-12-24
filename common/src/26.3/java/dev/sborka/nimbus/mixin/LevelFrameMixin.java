package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelFrameMixin {
    @Inject(
        method = "render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V",
        at = @At("HEAD")
    )
    private void nimbus$captureFog(GraphicsResourceAllocator allocator, boolean blockOutline,
                                   CameraRenderState cameraState, GpuBufferSlice fog, Vector4f fogColor,
                                   boolean sky, boolean consistentDepth, CallbackInfo ci) {
        FrameCapture.captureFog(fogColor);
    }
}
