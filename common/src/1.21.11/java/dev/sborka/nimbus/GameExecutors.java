package dev.sborka.nimbus;

import net.minecraft.util.Util;
import java.util.concurrent.Executor;

/** The game's worker pool; 1.21.11 moved the class that holds it. */
public final class GameExecutors {
    private GameExecutors() {}

    public static Executor background() {
        return Util.backgroundExecutor();
    }
}
