package dev.sborka.nimbus.fabric.mixin;

import dev.sborka.nimbus.fog.FogHooks;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric has no fog viewport event; hook the two vanilla fog setup methods instead. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Shadow private static float fogRed;
    @Shadow private static float fogGreen;
    @Shadow private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void nimbus$tintColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                         float darkenWorldFactor, CallbackInfo ci) {
        float[] color = FogHooks.tintColor(fogRed, fogGreen, fogBlue, partialTick);
        fogRed = color[0];
        fogGreen = color[1];
        fogBlue = color[2];
        RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0F);
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void nimbus$renderFog(Camera camera, FogRenderer.FogMode mode, float renderDistance,
                                         boolean thickFog, float partialTick, CallbackInfo ci) {
        if (mode != FogRenderer.FogMode.FOG_TERRAIN || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float far = FogHooks.applyFar(partialTick, renderDistance);
        if (far < 0.0F) {
            return;
        }
        RenderSystem.setShaderFogStart(0.0F);
        RenderSystem.setShaderFogEnd(far);
    }
}
