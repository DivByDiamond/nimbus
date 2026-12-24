package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iris renders the level through its own pipeline; draw the clouds after its final pass. */
@Mixin(LevelRenderer.class)
public abstract class IrisPostMixin {
    /** With clouds=off Iris skips the vanilla cloud pass; capture the same frame from the level render. */
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void nimbus$captureForIris(float partialTick, long gameTime, boolean renderOutline, Camera camera,
                                       GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f viewMatrix,
                                       Matrix4f projectionMatrix, CallbackInfo ci) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float tick = level.tickRateManager().runsNormally() ? partialTick : 1.0F;
        Vec3 cam = camera.getPosition();
        CloudsClient.captureIrisAtLevel(viewMatrix, projectionMatrix, tick, cam.x, cam.y, cam.z);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nimbus$drawAfterIris(CallbackInfo ci) {
        CloudsClient.renderIrisCaptured();
    }
}
