package dev.sborka.nimbus;

import dev.sborka.nimbus.mixin.LevelRendererAccessor;
import net.minecraft.client.Minecraft;

/** The client tick counter that drives cloud animation. */
public final class TickClock {
    private TickClock() {}

    public static int levelTicks() {
        return ((LevelRendererAccessor) (Object) Minecraft.getInstance().levelRenderer).nimbus$ticks();
    }
}
