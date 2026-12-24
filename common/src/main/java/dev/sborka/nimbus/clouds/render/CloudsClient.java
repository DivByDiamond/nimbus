package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.PlatformHooks;
import dev.sborka.nimbus.TickClock;
import dev.sborka.nimbus.clouds.config.CloudConfig;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;

/**
 * Client entry of the clouds. The mixin on {@code LevelRenderer#renderClouds} always cancels the vanilla clouds and
 * calls {@link #render} instead; there is no vanilla fallback.
 */
public final class CloudsClient {
    private static CloudRenderer renderer;

    private CloudsClient() {}

    /** Drops the GL resources on the next frame; called by each loader's resource reload hook. */
    public static void invalidate() {
        if (renderer != null) {
            renderer.invalidate();
        }
    }

    /**
     * Draws the clouds in place of the vanilla ones. A dimension with its own cloud renderer
     * ({@code DimensionSpecialEffects#renderClouds}) keeps it.
     */
    public static void render(PoseStack poseStack, Matrix4f viewMatrix, Matrix4f projectionMatrix, float partialTick,
                              double camX, double camY, double camZ) {
        render(poseStack, viewMatrix, projectionMatrix, partialTick, camX, camY, camZ, false);
    }

    public static void renderDirect(PoseStack poseStack, Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                    float partialTick, double camX, double camY, double camZ) {
        render(poseStack, viewMatrix, projectionMatrix, partialTick, camX, camY, camZ, true);
    }

    private static void render(PoseStack poseStack, Matrix4f viewMatrix, Matrix4f projectionMatrix, float partialTick,
                               double camX, double camY, double camZ, boolean direct) {
        RenderSystem.assertOnRenderThread();
        if (ShaderPackCheck.isShaderPackActive() && !irisActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || PlatformHooks.customClouds(level, levelTicks(), partialTick, poseStack, camX, camY,
            camZ, viewMatrix, projectionMatrix)) {
            return;
        }
        if (renderer == null) {
            renderer = new CloudRenderer();
        }
        renderer.render(viewMatrix, projectionMatrix, partialTick, camX, camY, camZ, direct);
    }

    /** Prepares a deferred frame if the backend needs an already open main pass; returns whether it drew. */
    public static boolean prepare(PoseStack poseStack, Matrix4f viewMatrix, Matrix4f projectionMatrix,
                                  float partialTick, double camX, double camY, double camZ) {
        RenderSystem.assertOnRenderThread();
        if (ShaderPackCheck.isShaderPackActive() && !irisActive()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || PlatformHooks.customClouds(level, levelTicks(), partialTick, poseStack, camX, camY,
            camZ, viewMatrix, projectionMatrix)) {
            return false;
        }
        if (renderer == null) {
            renderer = new CloudRenderer();
        }
        if (!renderer.deferred()) {
            return false;
        }
        renderer.render(viewMatrix, projectionMatrix, partialTick, camX, camY, camZ);
        return true;
    }

    /** Composites a deferred frame into the open pass, or false if the backend is not deferred. */
    public static boolean composite(Object renderPass) {
        if (renderer == null || !renderer.deferred()) {
            return false;
        }
        renderer.composite(renderPass);
        return true;
    }

    private static final Matrix4f IRIS_VIEW = new Matrix4f();
    private static final Matrix4f IRIS_PROJECTION = new Matrix4f();
    private static float irisPartialTick;
    private static double irisCamX;
    private static double irisCamY;
    private static double irisCamZ;
    private static boolean irisCaptured;

    public static boolean irisActive() {
        return ShaderPackCheck.isShaderPackActive()
            && (!ShaderPackCheck.turnsVanillaCloudsOff() || CloudConfig.showWithShaderPacks());
    }

    /**
     * True when an active pack forces vanilla clouds off and the user asked Nimbus to draw anyway. In that case
     * {@code Options#getCloudsType} is OFF, the vanilla cloud pass never runs and the frame must be captured from
     * the level render instead.
     */
    public static boolean irisCapturesAtLevel() {
        return ShaderPackCheck.isShaderPackActive()
            && ShaderPackCheck.turnsVanillaCloudsOff()
            && CloudConfig.showWithShaderPacks();
    }

    /**
     * Captures the cloud frame from the level render when the pack's {@code clouds=off} suppresses the cloud hook.
     * Does nothing otherwise, so a running cloud hook is never doubled.
     */
    public static void captureIrisAtLevel(Matrix4f view, Matrix4f projection, float partialTick, double camX,
                                          double camY, double camZ) {
        if (irisCapturesAtLevel()) {
            captureIris(view, projection, partialTick, camX, camY, camZ);
        }
    }

    /** Stores the cloud frame while Iris runs its own pipeline; drawn after the Iris final pass. */
    public static void captureIris(Matrix4f view, Matrix4f projection, float partialTick, double camX, double camY,
                                   double camZ) {
        IRIS_VIEW.set(view);
        IRIS_PROJECTION.set(projection);
        irisPartialTick = partialTick;
        irisCamX = camX;
        irisCamY = camY;
        irisCamZ = camZ;
        irisCaptured = true;
    }

    /** Draws the captured cloud frame after the Iris final pass into the main target with its depth. */
    public static void renderIrisCaptured() {
        if (!irisCaptured) {
            return;
        }
        irisCaptured = false;
        if (!irisActive()) {
            return;
        }
        renderDirect(new PoseStack(), new Matrix4f(IRIS_VIEW), new Matrix4f(IRIS_PROJECTION), irisPartialTick,
            irisCamX, irisCamY, irisCamZ);
    }

    /** Render-thread access to LevelRenderer's tick counter through the common accessor mixin. */
    public static int levelTicks() {
        return TickClock.levelTicks();
    }

    /** Smoothed GPU time of the cloud pass in milliseconds, negative before the first measurement. */
    public static double gpuMillis() {
        return renderer == null ? -1.0 : renderer.gpuMillis();
    }

    /** Per band wind offsets, headings and puff counts, for the dev test log. */
    public static String debugLine() {
        return renderer == null ? "no renderer" : renderer.debugLine();
    }

    /** Number of puffs that passed the frustum culling in the last frame. */
    public static int visiblePuffs() {
        return renderer == null ? 0 : renderer.visiblePuffs();
    }
}
