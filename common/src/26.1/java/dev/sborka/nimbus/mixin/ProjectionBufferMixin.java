package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.FrameCapture;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectionMatrixBuffer.class)
public abstract class ProjectionBufferMixin {
    /** GameRenderer uploads the level projection through this overload right before renderLevel. */
    @Inject(
        method = "getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;",
        at = @At("RETURN")
    )
    private void nimbus$captureProjection(Matrix4f projectionMatrix, CallbackInfoReturnable<GpuBufferSlice> cir) {
        FrameCapture.captureProjection(cir.getReturnValue(), projectionMatrix);
    }
}
