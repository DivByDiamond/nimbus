package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.fog.control.FogOverride;
import dev.sborka.nimbus.ClientAccess;
import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.WeatherState;
import dev.sborka.nimbus.WorldTime;
import dev.sborka.nimbus.api.NimbusClouds;
import dev.sborka.nimbus.clouds.config.CloudConfig;
import dev.sborka.nimbus.clouds.config.CloudSettings;
import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.clouds.field.CoverModel;
import dev.sborka.nimbus.clouds.field.mesh.BandGeometry;
import dev.sborka.nimbus.clouds.field.mesh.CameraImmersion;
import dev.sborka.nimbus.clouds.gl.GlContext;
import dev.sborka.nimbus.clouds.render.band.BandCuller;
import dev.sborka.nimbus.clouds.render.band.BandStreamer;
import dev.sborka.nimbus.clouds.shade.CloudFog;
import dev.sborka.nimbus.clouds.shade.CloudLight;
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

/**
 * One frame of clouds: advances the band winds, keeps every band's geometry around the camera, culls it, lights it and
 * hands the result to the {@link CloudBackend}. Nothing here talks to a graphics API.
 */
final class CloudRenderer implements AutoCloseable {
    /** Earth curvature of the sky dome: 1 / (2 R) with R = 14000 blocks; distant clouds sink to the horizon. */
    private static final float CURVATURE = 1.0f / 28000.0f;
    /** Extinction per unit of optical depth at the default density. */
    private static final float SIGMA = 0.075f;
    /** API shapes are opaque however thin their boxes are. */
    private static final float SHAPE_SIGMA = 1.0f;
    /** Logs the GPU time of the cloud pass every few seconds when the NIMBUS_GPU_STATS variable is set. */
    private static final boolean GPU_STATS = System.getenv("NIMBUS_GPU_STATS") != null;
    private static final long GPU_STATS_PERIOD_NANOS = 5_000_000_000L;

    private final Minecraft client = Minecraft.getInstance();
    private final CloudBackend backend = CloudBackends.create();
    private final ShapeLayer shapeLayer = new ShapeLayer();
    private final WindField wind = new WindField(BandWind.BANDS);
    private final List<BandStreamer> streamers = new ArrayList<>();
    private final BandCuller[] cullers = new BandCuller[BandSpec.COUNT];
    private final BandGeometry[] drawn = new BandGeometry[BandSpec.COUNT];
    private final float[] originX = new float[BandSpec.COUNT];
    private final float[] originZ = new float[BandSpec.COUNT];
    private final float[] shift = new float[BandSpec.COUNT];
    /** The window of each band that fades out after a change of shape, null when none does. */
    private final BandCuller[] fadeCullers = new BandCuller[BandSpec.COUNT];
    private final BandGeometry[] fading = new BandGeometry[BandSpec.COUNT];
    private final float[] fadeOriginX = new float[BandSpec.COUNT];
    private final float[] fadeOriginZ = new float[BandSpec.COUNT];
    private final float[] fadeShift = new float[BandSpec.COUNT];
    /** Weight of the current window of each band while it fades in, else 1. */
    private final float[] weight = new float[BandSpec.COUNT];
    /** 0..1 how far a band has melted away in rain; 1 skips its draw calls. */
    private final float[] hidden = new float[BandSpec.COUNT];

    private final Matrix4f rotation = new Matrix4f();
    private final Matrix4f rotationViewProj = new Matrix4f();
    private final Matrix4f cloudViewProj = new Matrix4f();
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
    private int visiblePuffs;
    /** Draw distance of the last frame, raised next to far terrain. */
    private int drawDistance;
    private long statsLogged;
    /** 0..1 how far the camera is inside a cloud. */
    private float immersion;

    CloudRenderer() {
        for (int b = 0; b < BandSpec.COUNT; b++) {
            cullers[b] = new BandCuller();
            fadeCullers[b] = new BandCuller();
        }
    }

    /** Called when the resource packs reload; GL objects are rebuilt lazily on the next frame. */
    void invalidate() {
        needsReload = true;
        failed = false;
    }

    double gpuMillis() {
        return backend.gpuMillis();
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
        return line.append("visible=").append(visiblePuffs).append(" path=").append(backend.name()).toString();
    }

    boolean deferred() {
        return backend.deferred();
    }

    void composite(Object renderPass) {
        backend.composite(renderPass);
    }

    void render(Matrix4f view, Matrix4f projection, float partialTick, double camX, double camY, double camZ) {
        render(view, projection, partialTick, camX, camY, camZ, false);
    }

    void render(Matrix4f view, Matrix4f projection, float partialTick, double camX, double camY, double camZ,
                boolean direct) {
        ClientLevel level = client.level;
        if (failed || level == null || ClientAccess.mainCamera(client).getFluidInCamera() != FogType.NONE
            || Float.isNaN(WorldCompat.cloudHeight(level))) {
            return;
        }
        if (!CloudConfig.enabled()) {
            diagnostics.skipped("switched off in nimbus.toml");
            return;
        }
        String unavailable = backend.unavailableReason();
        if (unavailable != null) {
            diagnostics.skipped(unavailable);
            return;
        }
        CloudSettings settings = CloudSettings.fromConfig();
        int scale = settings.halfResolution() ? 2 : 1;
        boolean started = false;
        try {
            // Opened first: loading and resizing touch GL state as well.
            backend.beginFrame();
            started = true;
            if (!ensureResources(scale)) {
                failed = true;
                return;
            }
            backend.setDirect(direct);
            backend.draw(prepare(level, settings, view, projection, partialTick, camX, camY, camZ, scale));
            diagnostics.firstClouds(backend, visiblePuffs, ClientAccess.mainTarget(client).width,
                ClientAccess.mainTarget(client).height);
            if (GPU_STATS) {
                logGpuStats(settings);
            }
        } catch (RuntimeException | LinkageError e) {
            Nimbus.LOGGER.error("Cloud renderer failed, clouds disabled until the next resource reload", e);
            failed = true;
        } finally {
            if (started) {
                backend.endFrame();
            }
        }
    }

    private void logGpuStats(CloudSettings settings) {
        long now = System.nanoTime();
        if (now - statsLogged < GPU_STATS_PERIOD_NANOS) {
            return;
        }
        statsLogged = now;
        RenderTarget main = ClientAccess.mainTarget(client);
        Nimbus.LOGGER.info("Cloud GPU time {} ms, screen {}x{}, half {}, distance {}, puffs {}, fps {}",
            String.format(java.util.Locale.ROOT, "%.3f", backend.gpuMillis()), main.width, main.height,
            settings.halfResolution(), drawDistance, visiblePuffs, client.getFps());
    }

    private boolean ensureResources(int scale) {
        if (needsReload || backend.outdated()) {
            close();
            try {
                backend.load(client.getResourceManager());
            } catch (Exception e) {
                Nimbus.LOGGER.error("Could not load the cloud shaders", e);
                return false;
            }
            for (BandSpec spec : BandSpec.BANDS) {
                streamers.add(new BandStreamer(spec, backend.createMesh(), backend.createMesh()));
            }
            needsReload = false;
            Nimbus.LOGGER.info("Cloud renderer initialized, path {}", backend.name());
        }
        RenderTarget main = ClientAccess.mainTarget(client);
        return backend.resize((main.width + scale - 1) / scale, (main.height + scale - 1) / scale);
    }

    private CloudFrame prepare(ClientLevel level, CloudSettings settings, Matrix4f view, Matrix4f projection,
                               float partialTick, double camX, double camY, double camZ, int scale) {
        float ticks = CloudsClient.levelTicks() + partialTick;
        float windSpeed = settings.windSpeed();
        if (!windStarted) {
            wind.start(Math.floorMod(level.getGameTime(), 1_000_000L), windSpeed);
            windStarted = true;
            lastTicks = ticks;
        }
        float rain = level.getRainLevel(partialTick);
        float thunder = level.getThunderLevel(partialTick);
        wind.advance(ticks - lastTicks, CoverModel.windFactor(rain, thunder) * windSpeed);
        lastTicks = ticks;

        rotation.set(view).m30(0.0f).m31(0.0f).m32(0.0f);
        rotationViewProj.set(projection).mul(rotation);
        rotation.positiveZ(forward).negate();

        projectionInverse.set(projection).invert();
        // Reversed depth (26.2+): near is NDC z = 1 and far is NDC z = 0.
        boolean reversed = GlContext.reversedDepth();
        float near = planeDistance(reversed ? 1.0f : -1.0f);
        float far = planeDistance(reversed ? 0.0f : 1.0f);
        // Next to far terrain (Distant Horizons, or a render distance raised by Bobby) the clouds reach as far as it
        // does, so the sky above the distant land is not empty.
        int reach = settings.followFarTerrain() ? DistantSky.terrainReach(backend.distantReach(),
            client.options.renderDistance().get() * 16, settings.drawDistance()) : 0;
        settings = settings.withDrawDistance(DistantSky.drawDistance(settings.drawDistance(), reach,
            settings.farDrawDistance()));
        drawDistance = settings.drawDistance();
        float curvature = DistantSky.curvature(CURVATURE, drawDistance);
        // The clouds get their own depth range: a near plane of a few blocks keeps the nearest face test exact far
        // away, and the far plane moves out with the far terrain. The composite maps the depth back.
        float cloudFar = reach > 0 ? DistantSky.farPlane(far, drawDistance) : far;
        float[] remap = DistantSky.depthRemap(near, far, Math.max(near, DistantSky.CLOUD_NEAR), cloudFar, reversed);
        cloudViewProj.identity().m22(remap[0]).m32(remap[1]).mul(rotationViewProj);
        frustum.set(cloudViewProj);

        float rawCover = (float) WeatherState.cloudiness(level.getGameTime(), WorldTime.dayTime(level), rain, thunder,
            FogOverride.client().frequency(FogConfig.frequency()), FogConfig.morningFog());
        float cover = CoverModel.scaleCover(rawCover, settings.cover());
        float cloudBase = WorldCompat.cloudHeight(level) + settings.baseOffset();
        visiblePuffs = 0;
        immersion = 0.0f;
        for (int b = 0; b < BandSpec.COUNT; b++) {
            BandStreamer streamer = streamers.get(b);
            BandSpec spec = streamer.spec();
            fading[b] = null;
            weight[b] = 1.0f;
            if (!settings.bandEnabled(spec.style())) {
                drawn[b] = null;
                hidden[b] = 1.0f;
                continue;
            }
            float threshold = CoverModel.threshold(cover, spec.coverBias());
            float heapSize = 1.0f;
            if (spec.style() == BandSpec.Style.CUMULUS) {
                threshold = CoverModel.adjustForAmount(threshold, settings.cumulusAmount());
                heapSize = settings.cumulusSize();
            }
            double offX = wind.offsetX(b);
            double offZ = wind.offsetZ(b);
            BandGeometry geometry = streamer.update(camX - offX, camZ - offZ,
                settings.generationRadius(spec.chunkSize()), threshold, cloudBase,
                (float) wind.wind(b).headingRadians(), heapSize);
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
            cullers[b].cull(geometry, frustum, originX[b], originZ[b], (float) camY, curvature, drawDistance);
            for (int r = 0; r < cullers[b].runs(); r++) {
                visiblePuffs += cullers[b].counts()[r];
            }
            BandGeometry old = backend.crossFades() ? streamer.previous() : null;
            if (old != null) {
                weight[b] = streamer.fade();
                fading[b] = old;
                fadeOriginX[b] = (float) (old.originX() + offX - camX);
                fadeOriginZ[b] = (float) (old.originZ() + offZ - camZ);
                fadeShift[b] = old.threshold() - threshold - hidden[b] * 2.5f;
                fadeCullers[b].cull(old, frustum, fadeOriginX[b], fadeOriginZ[b], (float) camY, curvature,
                    drawDistance);
                for (int r = 0; r < fadeCullers[b].runs(); r++) {
                    visiblePuffs += fadeCullers[b].counts()[r];
                }
            }
        }

        // A fog bank that cannot be seen on the terrain must not swallow the clouds either.
        float density = backend.terrainFogRemoved() ? 0.0f
            : (float) SkyMath.clamp01(FogHooks.density(partialTick));
        CloudFog.distanceRange(density, FogHooks.appliedFarDistance(), fogRange);
        // The y origin is the same for all bands: puff heights are world heights.
        CloudFrame.View values = new CloudFrame.View(ticks / 20.0f, curvature, near, far, forward.x, forward.y,
            forward.z, drawDistance, fogRange[0], fogRange[1], CloudFog.hideAll(density), scale, (float) -camY,
            cloudFar, remap[0], remap[1]);
        List<NimbusClouds.Box> shape = NimbusClouds.shape();
        CloudFrame.Shading shading = shading(level, settings, partialTick, cover);
        if (shape == null) {
            return new CloudFrame(rotationViewProj, cloudViewProj, values, visibleBands(), shading);
        }
        List<CloudFrame.Band> bands = shapeLayer.bands(backend, shape, camX, camZ);
        visiblePuffs = shape.size();
        CloudFrame.Shading opaque = new CloudFrame.Shading(shading.light(), shading.lightDir(), shading.fogColor(),
            SHAPE_SIGMA, shading.sunSin(), shapeLayer.immersion(camX, camY, camZ, ticks / 20.0f), true);
        return new CloudFrame(rotationViewProj, cloudViewProj, values, bands, opaque);
    }

    private List<CloudFrame.Band> visibleBands() {
        List<CloudFrame.Band> bands = new ArrayList<>(BandSpec.COUNT);
        for (int b = 0; b < BandSpec.COUNT; b++) {
            if (drawn[b] == null || hidden[b] >= 0.995f) {
                continue;
            }
            if (cullers[b].runs() > 0) {
                bands.add(new CloudFrame.Band(b, streamers.get(b).mesh(), originX[b], originZ[b], shift[b],
                    cullers[b].starts(), cullers[b].counts(), cullers[b].runs(), weight[b]));
            }
            if (fading[b] != null && fadeCullers[b].runs() > 0) {
                bands.add(new CloudFrame.Band(b, streamers.get(b).previousMesh(), fadeOriginX[b], fadeOriginZ[b],
                    fadeShift[b], fadeCullers[b].starts(), fadeCullers[b].counts(), fadeCullers[b].runs(),
                    1.0f - weight[b]));
            }
        }
        return bands;
    }

    private CloudFrame.Shading shading(ClientLevel level, CloudSettings settings, float partialTick, float cover) {
        float[] sun = SkyMath.sunDirection(WorldCompat.timeOfDay(level, partialTick));
        CloudLight.Result light = CloudLight.compute(sun[1], cover, level.getRainLevel(partialTick),
            level.getThunderLevel(partialTick), settings.density()).brightened(settings.brightness());
        float sign = CloudLight.sunLights(sun[1]) ? 1.0f : -1.0f;
        lightDir[0] = sun[0] * sign;
        lightDir[1] = sun[1] * sign;
        lightDir[2] = sun[2] * sign;
        float sigma = SIGMA * (settings.density() / (float) CloudConfig.DEFAULT_DENSITY)
            * (1.0f + 0.3f * light.greyness());
        return new CloudFrame.Shading(light, lightDir, WorldCompat.fogColor(), sigma, sun[1], immersion, false);
    }

    /** View distance of a depth plane (NDC z), from the inverse projection; robust to view bobbing. */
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
        shapeLayer.close();
        backend.close();
    }
}
