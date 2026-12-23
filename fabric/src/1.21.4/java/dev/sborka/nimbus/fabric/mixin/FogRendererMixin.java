package dev.sborka.nimbus.fabric.mixin;

import dev.sborka.nimbus.fog.FogHooks;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogParameters;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.21.2 fog is immutable FogParameters; hook the two pure methods that build it. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"), cancellable = true)
    private static void nimbus$tintColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                         float darkenWorldFactor, CallbackInfoReturnable<Vector4f> cir) {
        Vector4f color = cir.getReturnValue();
        float[] tinted = FogHooks.tintColor(color.x, color.y, color.z, partialTick);
        cir.setReturnValue(new Vector4f(tinted[0], tinted[1], tinted[2], color.w));
    }

    @Inject(method = "setupFog", at = @At("RETURN"), cancellable = true)
    private static void nimbus$renderFog(Camera camera, FogRenderer.FogMode mode, Vector4f color,
                                         float renderDistance, boolean thickFog, float partialTick,
                                         CallbackInfoReturnable<FogParameters> cir) {
        if (mode != FogRenderer.FogMode.FOG_TERRAIN || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        FogParameters params = cir.getReturnValue();
        if (params == FogParameters.NO_FOG) {
            return;
        }
        float far = FogHooks.applyFar(partialTick, renderDistance);
        if (far < 0.0F) {
            return;
        }
        cir.setReturnValue(new FogParameters(0.0F, far, params.shape(), params.red(), params.green(), params.blue(),
            params.alpha()));
    }
}
