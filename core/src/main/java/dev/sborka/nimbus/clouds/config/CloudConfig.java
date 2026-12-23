package dev.sborka.nimbus.clouds.config;

import dev.sborka.nimbus.config.ConfigFile;

/** The {@code [clouds]} section of {@code config/nimbus.toml}; declared on the file owned by FogConfig. */
public final class CloudConfig {
    public static final double DEFAULT_BASE_OFFSET = 60.0;
    public static final int DEFAULT_DRAW_DISTANCE = 1024;
    public static final double DEFAULT_DENSITY = 0.9;

    private static final String SECTION = "clouds";
    private static ConfigFile file;
    private static volatile Boolean testHalfResolution;
    private static volatile boolean testForceLegacy;
    private static volatile boolean testDisabled;

    private CloudConfig() {}

    /** Declares the clouds section on the given file. Called once while the config is set up. */
    public static void define(ConfigFile target) {
        file = target;
        target.bool(SECTION, "enabled",
                "Volumetric clouds; false shows no clouds at all (the vanilla clouds are always off)", true)
            .decimal(SECTION, "cloudBaseOffset", "Blocks added to the dimension cloud height (192); 60 puts the cumulus "
                + "base at Y 252, altocumulus at ~402 and cirrus at ~562", DEFAULT_BASE_OFFSET, -128.0, 512.0)
            .decimal(SECTION, "density",
                "Opacity of a dense cloud core, 0 to 1 (edges stay soft, rain makes clouds denser)",
                DEFAULT_DENSITY, 0.2, 1.0)
            .integer(SECTION, "drawDistance", "How far clouds are generated and drawn, in blocks",
                DEFAULT_DRAW_DISTANCE, 256, 2048)
            .bool(SECTION, "halfResolution",
                "Render the cloud passes at half resolution (much cheaper, edges stay smooth)", true)
            .bool(SECTION, "forceLegacyPath",
                "Use the OpenGL 3.3 code path even when OpenGL 4.3 is available (for testing)", false);
    }

    public static boolean enabled() {
        return !testDisabled && file.getBool(SECTION, "enabled");
    }

    public static double baseOffset() {
        return file.getDouble(SECTION, "cloudBaseOffset");
    }

    public static double density() {
        return file.getDouble(SECTION, "density");
    }

    public static int drawDistance() {
        return file.getInt(SECTION, "drawDistance");
    }

    /** Whether the OpenGL 3.3 path is forced, by the config or by the dev test driver. */
    public static boolean forceLegacyPath() {
        return testForceLegacy || file.getBool(SECTION, "forceLegacyPath");
    }

    /** Whether the cloud passes run at half resolution, by the config or by the dev test driver. */
    public static boolean halfResolution() {
        Boolean test = testHalfResolution;
        return test != null ? test : file.getBool(SECTION, "halfResolution");
    }

    /** Dev test hook: forces half (true) or full (false) resolution; null follows the config. */
    public static void setTestHalfResolution(Boolean half) {
        testHalfResolution = half;
    }

    /** Dev test hook: forces the legacy path regardless of the config file. */
    public static void setTestForceLegacy(boolean force) {
        testForceLegacy = force;
    }

    /** Dev test hook: hides the clouds entirely, for screenshots of the sky alone and for the cost of the pass. */
    public static void setTestDisabled(boolean disabled) {
        testDisabled = disabled;
    }
}
