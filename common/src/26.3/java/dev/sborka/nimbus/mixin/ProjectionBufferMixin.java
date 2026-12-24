package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectionMatrixBuffer.class)
public abstract class ProjectionBufferMixin {
    /** 26.3 moved the projection buffer type into renderpearl. */
    @Inject(
        method = "getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;",
        at = @At("RETURN")
    )
    private void nimbus$captureProjection(Matrix4f projectionMatrix, CallbackInfoReturnable<GpuBufferSlice> cir) {
        FrameCapture.captureProjection(cir.getReturnValue(), projectionMatrix);
    }
}
