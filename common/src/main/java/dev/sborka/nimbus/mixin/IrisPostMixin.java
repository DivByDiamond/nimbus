package dev.sborka.nimbus.mixin;

import dev.sborka.nimbus.clouds.render.CloudsClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iris renders the level through its own pipeline; draw the clouds after its final pass. */
@Mixin(LevelRenderer.class)
public abstract class IrisPostMixin {
    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nimbus$drawAfterIris(CallbackInfo ci) {
        CloudsClient.renderIrisCaptured();
    }
}
