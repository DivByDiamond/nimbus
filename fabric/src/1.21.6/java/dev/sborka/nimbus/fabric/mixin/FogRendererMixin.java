package dev.sborka.nimbus.fabric.mixin;

import dev.sborka.nimbus.fog.FogHooks;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.ModifyArgs;

/** 1.21.6 writes the fog into a uniform buffer; hook the colour and the values on their way into it. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"), cancellable = true)
    private void nimbus$tintColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                  float darkenWorldAmount, boolean thickFog,
                                  CallbackInfoReturnable<Vector4f> cir) {
        Vector4f color = cir.getReturnValue();
        float[] tinted = FogHooks.tintColor(color.x, color.y, color.z, partialTick);
        cir.setReturnValue(new Vector4f(tinted[0], tinted[1], tinted[2], color.w));
    }

    /** Arguments: buffer, position, colour, environmental start and end, render distance start and end, ... */
    @ModifyArgs(method = "setupFog", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void nimbus$denseFog(Args args) {
        Minecraft client = Minecraft.getInstance();
        if (client.gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        float renderDistanceEnd = args.get(6);
        float far = FogHooks.applyFar(client.getDeltaTracker().getGameTimeDeltaPartialTick(false), renderDistanceEnd);
        if (far >= 0.0F) {
            args.set(3, 0.0F);
            args.set(4, far);
        }
    }
}
