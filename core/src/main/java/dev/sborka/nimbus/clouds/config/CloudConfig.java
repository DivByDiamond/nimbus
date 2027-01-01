package dev.sborka.nimbus.clouds.config;

import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.config.ConfigFile;

/** The {@code [clouds]} section of {@code config/nimbus.toml}; declared on the file owned by FogConfig. */
public final class CloudConfig {
    public static final double DEFAULT_BASE_OFFSET = 60.0;
    public static final int DEFAULT_DRAW_DISTANCE = 1024;
    public static final double DEFAULT_DENSITY = 0.9;
    public static final double DEFAULT_COVER = 1.0;
    public static final double DEFAULT_CUMULUS_SIZE = 1.0;
    public static final double DEFAULT_CUMULUS_AMOUNT = 1.0;
    public static final double DEFAULT_WIND_SPEED = 1.0;
    public static final int DEFAULT_FAR_DRAW_DISTANCE = 6144;
    public static final double DEFAULT_BRIGHTNESS = 1.0;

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
                "Use the OpenGL 3.3 code path even when OpenGL 4.3 is available (for testing)", false)
            .bool(SECTION, "showWithShaderPacks",
                "Draw the clouds even when the shader pack asks for vanilla clouds off; turn the pack's own clouds off "
                    + "in the pack settings, otherwise there are two layers", false)
            .decimal(SECTION, "cover",
                "Multiplier on the weather cloud cover, 1 leaves the sky unchanged", DEFAULT_COVER, 0.25, 2.0)
            .decimal(SECTION, "cumulusSize",
                "Size multiplier of the big cumulus heaps, 1 leaves them unchanged",
                DEFAULT_CUMULUS_SIZE, 0.5, 1.5)
            .decimal(SECTION, "cumulusAmount",
                "Multiplier on how many cumulus heaps form, 1 leaves the sky unchanged",
                DEFAULT_CUMULUS_AMOUNT, 0.25, 2.0)
            .bool(SECTION, "cumulus", "Show the low cumulus band", true)
            .bool(SECTION, "altocumulus", "Show the middle altocumulus band", true)
            .bool(SECTION, "cirrus", "Show the high cirrus band", true)
            .decimal(SECTION, "windSpeed",
                "Multiplier on how fast the clouds drift, 1 leaves the wind unchanged",
                DEFAULT_WIND_SPEED, 0.0, 3.0)
            .decimal(SECTION, "brightness",
                "Multiplier on the light of the clouds, 1 leaves them unchanged (above 1 gives whiter undersides)",
                DEFAULT_BRIGHTNESS, 0.5, 1.5)
            .bool(SECTION, "followFarTerrain",
                "Clouds reach as far as far terrain does: Distant Horizons LODs, or a render distance raised past the "
                    + "draw distance (Bobby)", true)
            .integer(SECTION, "farDrawDistance",
                "Longest cloud draw distance next to far terrain, in blocks", DEFAULT_FAR_DRAW_DISTANCE, 2048, 8192);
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

    /** Whether Nimbus draws when an active shader pack asks for vanilla clouds to be off. */
    public static boolean showWithShaderPacks() {
        return file.getBool(SECTION, "showWithShaderPacks");
    }

    /** Multiplier on the weather cloud cover. */
    public static double cover() {
        return file.getDouble(SECTION, "cover");
    }

    /** Size multiplier of the cumulus heaps. */
    public static double cumulusSize() {
        return file.getDouble(SECTION, "cumulusSize");
    }

    /** Multiplier on how many cumulus heaps form. */
    public static double cumulusAmount() {
        return file.getDouble(SECTION, "cumulusAmount");
    }

    /** Whether one of the altitude bands is drawn. */
    public static boolean bandEnabled(BandSpec.Style style) {
        return switch (style) {
            case CUMULUS -> file.getBool(SECTION, "cumulus");
            case ALTOCUMULUS -> file.getBool(SECTION, "altocumulus");
            case CIRRUS -> file.getBool(SECTION, "cirrus");
        };
    }

    /** Multiplier on the cloud drift speed. */
    public static double windSpeed() {
        return file.getDouble(SECTION, "windSpeed");
    }

    /** Multiplier on the light of the clouds. */
    public static double brightness() {
        return file.getDouble(SECTION, "brightness");
    }

    /** Whether the clouds reach as far as far terrain (Distant Horizons, Bobby). */
    public static boolean followFarTerrain() {
        return file.getBool(SECTION, "followFarTerrain");
    }

    /** Longest cloud draw distance next to far terrain, in blocks. */
    public static int farDrawDistance() {
        return file.getInt(SECTION, "farDrawDistance");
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
