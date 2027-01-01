package dev.sborka.nimbus.fog;

import dev.sborka.nimbus.clouds.config.CloudConfig;
import dev.sborka.nimbus.config.ConfigFile;

import java.io.IOException;
import java.nio.file.Path;

/** Top level keys of {@code config/nimbus.toml} (fog) and the owner of the file; clouds live in {@link CloudConfig}. */
public final class FogConfig {
    private static final ConfigFile FILE = new ConfigFile();

    static {
        FILE.bool("", "enabled", "Rare dense fog: a weather event that rolls in for a few minutes", false)
            .decimal("", "maxIntensity", "Strongest fog density, 0 to 1", 0.9, 0.0, 1.0)
            .integer("", "minDistance", "Visibility in blocks at the densest fog", 12, 2, 256)
            .decimal("", "frequency", "How often fog happens (1 = about once per 8 game days, higher = more often)",
                1.0, 0.1, 10.0)
            .bool("", "morningFog", "A fog that happens around sunrise is thicker", true);
        CloudConfig.define(FILE);
    }

    private FogConfig() {}

    /** Reads (and completes) the config file. Called once by the loader entry point. */
    public static void load(Path file) throws IOException {
        FILE.load(file);
    }

    public static boolean enabled() {
        return FILE.getBool("", "enabled");
    }

    public static double maxIntensity() {
        return FILE.getDouble("", "maxIntensity");
    }

    public static int minDistance() {
        return FILE.getInt("", "minDistance");
    }

    public static double frequency() {
        return FILE.getDouble("", "frequency");
    }

    public static boolean morningFog() {
        return FILE.getBool("", "morningFog");
    }

    static ConfigFile file() {
        return FILE;
    }

    /** The loaded config file with all declared entries, for the shared settings screen. */
    public static ConfigFile configFile() {
        return FILE;
    }
}
