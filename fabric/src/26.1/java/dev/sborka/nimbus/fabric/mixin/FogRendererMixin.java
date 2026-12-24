package dev.sborka.nimbus.fabric.mixin;

import dev.sborka.nimbus.fog.FogHooks;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 26.1 fills a fog destination object in computeFogColor and returns FogData from setupFog. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("TAIL"))
    private void nimbus$tintColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                  float darkenWorldAmount, Vector4f dest, CallbackInfo ci) {
        float[] tinted = FogHooks.tintColor(dest.x, dest.y, dest.z, partialTick);
        dest.set(tinted[0], tinted[1], tinted[2], dest.w);
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void nimbus$denseFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker,
                                 float darkenWorldAmount, ClientLevel level,
                                 CallbackInfoReturnable<FogData> cir) {
        if (camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        FogData fog = cir.getReturnValue();
        float far = FogHooks.applyFar(deltaTracker.getGameTimeDeltaPartialTick(false), fog.renderDistanceEnd);
        if (far >= 0.0F) {
            fog.environmentalStart = 0.0F;
            fog.environmentalEnd = far;
        }
    }
}
