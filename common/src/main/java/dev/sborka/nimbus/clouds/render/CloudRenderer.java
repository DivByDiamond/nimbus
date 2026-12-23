package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.fog.control.FogOverride;
import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.WeatherState;
import dev.sborka.nimbus.clouds.config.CloudConfig;
import dev.sborka.nimbus.clouds.config.CloudSettings;
import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.clouds.field.CoverModel;
import dev.sborka.nimbus.clouds.field.mesh.BandGeometry;
import dev.sborka.nimbus.clouds.field.mesh.CameraImmersion;
import dev.sborka.nimbus.clouds.gl.CloudTargets;
import dev.sborka.nimbus.clouds.gl.GlSupport;
import dev.sborka.nimbus.clouds.gl.GpuTimer;
import dev.sborka.nimbus.clouds.render.band.BandCuller;
import dev.sborka.nimbus.clouds.render.band.BandStreamer;
import dev.sborka.nimbus.clouds.render.pass.CompositePass;
import dev.sborka.nimbus.clouds.render.pass.PuffPass;
import dev.sborka.nimbus.clouds.shade.CloudFog;
import dev.sborka.nimbus.clouds.wind.BandWind;
import dev.sborka.nimbus.clouds.wind.WindField;
import dev.sborka.nimbus.fog.FogHooks;
import dev.sborka.nimbus.fog.FogConfig;
import dev.sborka.nimbus.math.SkyMath;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.material.FogType;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/**
 * One frame of clouds: advances the band winds, keeps every band's geometry around the camera, culls it, runs the
 * nearest surface pass and the thickness pass into the offscreen G-buffer and composites the result into the scene.
 * Both GL paths share all of this; they differ only in texture allocation and instance submission.
 */
final class CloudRenderer implements AutoCloseable {
    /** Earth curvature of the sky dome: 1 / (2 R) with R = 14000 blocks; distant clouds sink to the horizon. */
    private static final float CURVATURE = 1.0f / 28000.0f;
    /** Logs the GPU time of the cloud pass every few seconds when the NIMBUS_GPU_STATS variable is set. */
    private static final boolean GPU_STATS = System.getenv("NIMBUS_GPU_STATS") != null;
    private static final long GPU_STATS_PERIOD_NANOS = 5_000_000_000L;

    private final Minecraft client = Minecraft.getInstance();
    private final PuffPass puffPass = new PuffPass();
    private final CompositePass composite = new CompositePass();
    private final CloudTargets targets = new CloudTargets();
    private final GpuTimer timer = new GpuTimer();
    private final WindField wind = new WindField(BandWind.BANDS);
    private final List<BandStreamer> streamers = new ArrayList<>();
    private final BandCuller[] cullers = new BandCuller[BandSpec.COUNT];
    private final BandGeometry[] drawn = new BandGeometry[BandSpec.COUNT];
    private final float[] originX = new float[BandSpec.COUNT];
    private final float[] originZ = new float[BandSpec.COUNT];
    private final float[] shift = new float[BandSpec.COUNT];
    /** 0..1 how far a band has melted away in rain; 1 skips its draw calls. */
    private final float[] hidden = new float[BandSpec.COUNT];

    private final Matrix4f rotation = new Matrix4f();
    private final Matrix4f rotationViewProj = new Matrix4f();
    private final Matrix4f projectionInverse = new Matrix4f();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private final Vector3f forward = new Vector3f();
    private final Vector4f planePoint = new Vector4f();
    private final float[] fogRange = new float[2];
    private final float[] lightDir = new float[3];

    private boolean needsReload = true;
    private boolean failed;
    private final CloudDiagnostics diagnostics = new CloudDiagnostics();
    private boolean windStarted;
    private float lastTicks = -1.0f;
    private GlSupport.Path activePath = GlSupport.Path.NONE;
    private int visiblePuffs;
    private long statsLogged;
    private float originY;
    /** 0..1 how far the camera is inside a cloud. */
    private float immersion;
    private int resolutionScale = 1;

    CloudRenderer() {
        for (int b = 0; b < BandSpec.COUNT; b++) {
            cullers[b] = new BandCuller();
        }
    }

    /** Called when the resource packs reload; GL objects are rebuilt lazily on the next frame. */
    void invalidate() {
        needsReload = true;
        failed = false;
    }

    double gpuMillis() {
        return timer.averageMs();
    }

    int visiblePuffs() {
        return visiblePuffs;
    }

    /** One line for logs: per band wind offset, heading and puff count. */
    String debugLine() {
        StringBuilder line = new StringBuilder(160);
        for (int b = 0; b < BandSpec.COUNT; b++) {
            BandGeometry g = drawn[b];
            line.append(String.format(java.util.Locale.ROOT, "band%d off=(%.1f, %.1f) heading=%.0f puffs=%d; ", b,
                wind.offsetX(b), wind.offsetZ(b), Math.toDegrees(wind.wind(b).headingAt(wind.clock())),
                g == null ? 0 : g.puffs()));
        }
        return line.append("visible=").append(visiblePuffs).append(" path=").append(activePath).toString();
    }

    void render(Matrix4f view, Matrix4f projection, float partialTick, double camX, double camY, double camZ) {
        ClientLevel level = client.level;
        if (failed || level == null || client.gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE
            || Float.isNaN(level.effects().getCloudHeight())) {
            return;
        }
        if (!CloudConfig.enabled()) {
            diagnostics.skipped("switched off in nimbus.toml");
            return;
        }
        if (ShaderPackCheck.isShaderPackActive()) {
            diagnostics.skipped("a shader pack is active and draws its own sky");
            return;
        }
        GlSupport.Path path = GlSupport.path();
        if (path == GlSupport.Path.NONE) {
            diagnostics.skipped("OpenGL 3.3 is not available, the context is " + GL11.glGetString(GL11.GL_VERSION));
            return;
        }
        CloudSettings settings = CloudSettings.fromConfig();
        try {
            if (!ensureResources(path, settings.halfResolution() ? 2 : 1)) {
                failed = true;
                return;
            }
            diagnostics.clearErrors();
            timer.begin();
            prepare(level, settings, view, projection, partialTick, camX, camY, camZ);
            diagnostics.checkStage("prepare");
            CloudPasses.drawPasses(client, targets, puffPass, activePath, streamers, drawn, cullers, hidden,
                originX, originZ, shift, originY);
            diagnostics.checkStage("cloud passes");
            CloudPasses.drawComposite(level, settings, partialTick, client, composite, targets,
                rotationViewProj, resolutionScale, lightDir, immersion);
            diagnostics.checkStage("composite");
            diagnostics.firstClouds(activePath, visiblePuffs, client.getMainRenderTarget().width,
                client.getMainRenderTarget().height);
            if (GPU_STATS) {
                logGpuStats(settings);
            }
        } catch (RuntimeException | LinkageError e) {
            Nimbus.LOGGER.error("Cloud renderer failed, clouds disabled until the next resource reload", e);
            failed = true;
        } finally {
            timer.end();
            CloudPasses.restoreState(client);
        }
    }

    private void logGpuStats(CloudSettings settings) {
        long now = System.nanoTime();
        if (now - statsLogged < GPU_STATS_PERIOD_NANOS) {
            return;
        }
        statsLogged = now;
        RenderTarget main = client.getMainRenderTarget();
        Nimbus.LOGGER.info("Cloud GPU time {} ms, screen {}x{}, half {}, distance {}, puffs {}, fps {}",
            String.format(java.util.Locale.ROOT, "%.3f", timer.averageMs()), main.width, main.height,
            settings.halfResolution(), settings.drawDistance(), visiblePuffs, client.getFps());
    }

    private boolean ensureResources(GlSupport.Path path, int scale) {
        if (needsReload || path != activePath) {
            close();
            try {
                puffPass.load(client.getResourceManager());
                composite.load(client.getResourceManager());
            } catch (Exception e) {
                Nimbus.LOGGER.error("Could not load the cloud shaders", e);
                return false;
            }
            for (BandSpec spec : BandSpec.BANDS) {
                streamers.add(new BandStreamer(spec));
            }
            needsReload = false;
            activePath = path;
            Nimbus.LOGGER.info("Cloud renderer initialized, path {}", path);
        }
        RenderTarget main = client.getMainRenderTarget();
        resolutionScale = scale;
        int width = (main.width + scale - 1) / scale;
        int height = (main.height + scale - 1) / scale;
        if (!targets.matches(width, height, path) && !targets.create(width, height, path)) {
            return false;
        }
        return puffPass.ready() && composite.ready();
    }

    private void prepare(ClientLevel level, CloudSettings settings, Matrix4f view, Matrix4f projection,
                         float partialTick, double camX, double camY, double camZ) {
        float ticks = CloudsClient.levelTicks() + partialTick;
        if (!windStarted) {
            wind.start(Math.floorMod(level.getGameTime(), 1_000_000L));
            windStarted = true;
            lastTicks = ticks;
        }
        float rain = level.getRainLevel(partialTick);
        float thunder = level.getThunderLevel(partialTick);
        wind.advance(ticks - lastTicks, CoverModel.windFactor(rain, thunder));
        lastTicks = ticks;

        rotation.set(view).m30(0.0f).m31(0.0f).m32(0.0f);
        rotationViewProj.set(projection).mul(rotation);
        frustum.set(rotationViewProj);
        rotation.positiveZ(forward).negate();

        float cover = (float) WeatherState.cloudiness(level.getGameTime(), level.getDayTime(), rain, thunder,
            FogOverride.client().frequency(FogConfig.frequency()), FogConfig.morningFog());
        float cloudBase = level.effects().getCloudHeight() + settings.baseOffset();
        visiblePuffs = 0;
        immersion = 0.0f;
        for (int b = 0; b < BandSpec.COUNT; b++) {
            BandStreamer streamer = streamers.get(b);
            BandSpec spec = streamer.spec();
            float threshold = CoverModel.threshold(cover, spec.coverBias());
            double offX = wind.offsetX(b);
            double offZ = wind.offsetZ(b);
            BandGeometry geometry = streamer.update(camX - offX, camZ - offZ,
                settings.generationRadius(spec.chunkSize()), threshold, cloudBase,
                (float) wind.wind(b).headingRadians());
            drawn[b] = geometry;
            if (geometry == null) {
                continue;
            }
            // Exact per band origin in double precision: anchor plus this band's own wind offset, camera relative.
            originX[b] = (float) (geometry.originX() + offX - camX);
            originZ[b] = (float) (geometry.originZ() + offZ - camZ);
            // In rain only the lowest deck matters: the upper bands melt away (their puffs shrink to nothing) and
            // are not drawn at all once gone.
            hidden[b] = b == 0 ? 0.0f : (float) SkyMath.smoothstep(0.15, 0.65, rain);
            shift[b] = geometry.threshold() - threshold - hidden[b] * 2.5f;
            immersion = Math.max(immersion, CameraImmersion.of(geometry, -originX[b], (float) camY, -originZ[b],
                shift[b], ticks / 20.0f));
            cullers[b].cull(geometry, frustum, originX[b], originZ[b], (float) camY, CURVATURE,
                settings.drawDistance());
            for (int r = 0; r < cullers[b].runs(); r++) {
                visiblePuffs += cullers[b].counts()[r];
            }
        }

        projectionInverse.set(projection).invert();
        float near = planeDistance(-1.0f);
        float far = planeDistance(1.0f);
        float density = (float) SkyMath.clamp01(FogHooks.density(partialTick));
        CloudFog.distanceRange(density, FogHooks.appliedFarDistance(), fogRange);
        puffPass.beginFrame(rotationViewProj, new PuffPass.FrameView(ticks / 20.0f, CURVATURE, near, far,
            forward.x, forward.y, forward.z, settings.drawDistance(), fogRange[0], fogRange[1],
            CloudFog.hideAll(density), resolutionScale));
        // The y origin is the same for all bands: puff heights are world heights.
        originY = (float) -camY;
    }

    /** View distance of the near (-1) or far (1) plane, from the inverse projection; robust to view bobbing. */
    private float planeDistance(float ndcZ) {
        planePoint.set(0.0f, 0.0f, ndcZ, 1.0f);
        projectionInverse.transform(planePoint);
        return -planePoint.z / planePoint.w;
    }

    @Override
    public void close() {
        for (BandStreamer streamer : streamers) {
            streamer.close();
        }
        streamers.clear();
        java.util.Arrays.fill(drawn, null);
        puffPass.close();
        composite.close();
        targets.close();
        timer.close();
        activePath = GlSupport.Path.NONE;
    }
}
