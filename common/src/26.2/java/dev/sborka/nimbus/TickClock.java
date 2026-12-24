package dev.sborka.nimbus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** 26.2 removed LevelRenderer's own tick counter; level game time is the cloud animation clock. */
public final class TickClock {
    private TickClock() {}

    public static int levelTicks() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0 : (int) level.getGameTime();
    }
}
