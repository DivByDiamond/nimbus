package dev.sborka.nimbus.fog;

import dev.sborka.nimbus.WorldTime;
import dev.sborka.nimbus.fog.control.FogOverride;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/** Loader-neutral fog state; loaders feed it client ticks, disconnect events and fog render values. */
public final class FogHooks {
    /** Fog fades out when the camera is under a roof or underground; smoothed so it never pops. */
    private static double exposure = 0.0;
    private static double lastExposure = 0.0;

    /** Dev tests force a density here (0..1); a negative value means "use the real fog model". */
    private static volatile double testOverride = -1.0;

    /** Far distance of our dense fog as applied to the terrain in the last frame, or a negative value without fog. */
    private static volatile float appliedFar = -1.0f;

    private FogHooks() {}

    /** Far distance of the dense fog that was applied to the terrain in the current frame, or negative. */
    public static float appliedFarDistance() {
        return appliedFar;
    }

    /** Used only by the client test driver to take reproducible screenshots. */
    public static void setTestOverride(double density) {
        testOverride = density;
    }

    /** The next server sends its own state; singleplayer worlds must not inherit the last one. */
    public static void reset() {
        FogOverride.setClient(FogOverride.NONE);
    }

    /** Advances the open-sky exposure; call once per client tick. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        lastExposure = exposure;
        if (level == null || Minecraft.getInstance().player == null) {
            exposure = 0.0;
            return;
        }
        BlockPos eye = BlockPos.containing(Minecraft.getInstance().player.getEyePosition());
        double target = hasOpenSky(level) && level.canSeeSky(eye) ? 1.0 : 0.0;
        exposure += (target - exposure) * 0.05;
    }

    /** Fog banks belong to overworld-like dimensions: the Nether and the End have their own atmosphere. */
    private static boolean hasOpenSky(ClientLevel level) {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling();
    }

    /** Current fog density 0..1 as the fog itself uses it (test override, exposure and config included). */
    public static double density(float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !FogConfig.enabled() || !hasOpenSky(level)) {
            return 0.0;
        }
        if (testOverride >= 0.0) {
            return testOverride;
        }
        FogOverride control = FogOverride.client();
        double natural = FogModel.intensity(level.getGameTime(), WorldTime.dayTime(level), level.getRainLevel(partialTick),
            FogConfig.maxIntensity(), control.frequency(FogConfig.frequency()), FogConfig.morningFog());
        double raw = control.apply(natural, level.getGameTime());
        double shown = lastExposure + (exposure - lastExposure) * partialTick;
        return raw * shown;
    }

    /** Returns the shortened far distance for terrain fog, or a negative value when the fog is off this frame. */
    public static float applyFar(float partialTick, float farPlaneDistance) {
        double density = density(partialTick);
        if (density < 0.001) {
            appliedFar = -1.0f;
            return -1.0f;
        }
        float far = FogModel.farDistance(farPlaneDistance, density, FogConfig.minDistance());
        appliedFar = far;
        return far;
    }

    /** Tints the fog colour toward cool gray at the current density; returns r, g, b. */
    public static float[] tintColor(float red, float green, float blue, float partialTick) {
        double density = density(partialTick);
        if (density < 0.001) {
            return new float[] {red, green, blue};
        }
        // Pull the color toward a cool gray that keeps the current brightness, so fog still darkens at dusk.
        float luminance = 0.3f * red + 0.59f * green + 0.11f * blue;
        float mix = (float) Math.min(density, 1.0);
        return new float[] {
            lerp(red, luminance * 0.92f + 0.04f, mix),
            lerp(green, luminance * 0.96f + 0.05f, mix),
            lerp(blue, luminance * 1.00f + 0.07f, mix)
        };
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
