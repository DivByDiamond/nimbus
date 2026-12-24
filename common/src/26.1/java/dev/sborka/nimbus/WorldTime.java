package dev.sborka.nimbus;

import net.minecraft.client.multiplayer.ClientLevel;

/** Day time in ticks, the clock that drives fog and cloud cover. 26.1 moved it to the overworld clock. */
public final class WorldTime {
    private WorldTime() {}

    public static long dayTime(ClientLevel level) {
        return level.getOverworldClockTime();
    }
}
