package dev.sborka.nimbus.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the level tick counter; Fabric does not patch a getter onto LevelRenderer. */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("ticks")
    int nimbus$ticks();
}
