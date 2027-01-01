package dev.sborka.nimbus.clouds.render.band;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.clouds.config.CloudSettings;
import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.clouds.field.CloudField;
import dev.sborka.nimbus.clouds.field.CoverModel;
import dev.sborka.nimbus.clouds.field.mesh.BandGeometry;
import dev.sborka.nimbus.clouds.render.CloudMesh;

import java.util.concurrent.CompletableFuture;
import dev.sborka.nimbus.GameExecutors;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the geometry of one band around the camera: when the camera's band-space position leaves the anchor chunk
 * (camera movement or the band's own wind), when the cover moved by more than the rebuild step or when the settings
 * changed, a new window is generated on a background thread. The previous geometry stays on screen until the new
 * one is uploaded. One request per band is in flight at a time.
 *
 * <p>A window moved by the camera or the wind holds the same heaps, so it simply replaces the old one. A window built
 * for another cover (rain coming or going) or other settings has heaps of other sizes: the old window stays in its own
 * mesh and fades out while the new one fades in, so the clouds change shape smoothly instead of jumping.
 */
public final class BandStreamer implements AutoCloseable {
    /** Seconds of the cross-fade between two windows of different shape. */
    private static final float FADE_SECONDS = 1.6f;

    private final BandSpec spec;
    private CloudMesh mesh;
    /** Holds the fading window during a cross-fade; the next upload goes here. */
    private CloudMesh spare;
    @Nullable private BandGeometry current;
    @Nullable private BandGeometry previous;
    private long fadeStart;
    @Nullable private CompletableFuture<BandGeometry> pending;
    private boolean loggedFailure;

    public BandStreamer(BandSpec spec, CloudMesh mesh, CloudMesh spare) {
        this.spec = spec;
        this.mesh = mesh;
        this.spare = spare;
    }

    /**
     * Uploads a finished window and requests a new one when needed. Render thread.
     *
     * @param bandX      camera position in band space (world minus the band's wind offset)
     * @param bandZ      camera position in band space
     * @param radius     window radius in blocks
     * @param threshold  live cover threshold of this band
     * @param cloudBase  world Y of the cloud base
     * @param streetAxis fixed cloud street direction of this band in radians
     * @param heapSize   size multiplier of the cumulus heaps
     * @return the geometry that is on the GPU now, or null before the first upload
     */
    @Nullable
    public BandGeometry update(double bandX, double bandZ, int radius, float threshold, float cloudBase,
                               float streetAxis, float heapSize) {
        collect();
        float chunk = spec.chunkSize();
        int anchorX = (int) Math.floor(bandX / chunk);
        int anchorZ = (int) Math.floor(bandZ / chunk);
        BandGeometry g = current;
        if (g != null && Math.abs(anchorX - g.anchorX()) < CloudSettings.REBUILD_CHUNKS
            && Math.abs(anchorZ - g.anchorZ()) < CloudSettings.REBUILD_CHUNKS) {
            // The window has room for some drift: keep the anchor and rebuild far less often.
            anchorX = g.anchorX();
            anchorZ = g.anchorZ();
        }
        // No new window while one fades in: it would cut the fade short.
        if (pending == null && previous == null && stale(anchorX, anchorZ, radius, threshold, cloudBase, heapSize)) {
            CloudField.Request request = new CloudField.Request(spec, anchorX, anchorZ, radius, threshold, cloudBase,
                streetAxis, heapSize);
            pending = CompletableFuture.supplyAsync(() -> CloudField.generate(request), GameExecutors.background());
        }
        return current;
    }

    private void collect() {
        if (previous != null && fade() >= 1.0f) {
            previous = null;
        }
        if (pending == null || !pending.isDone()) {
            return;
        }
        CompletableFuture<BandGeometry> done = pending;
        pending = null;
        try {
            BandGeometry geometry = done.join();
            BandGeometry old = current;
            if (old != null && reshaped(old, geometry)) {
                // The old window keeps its mesh and fades out; the new one goes into the spare mesh.
                spare.upload(geometry.data(), geometry.puffs());
                CloudMesh shown = mesh;
                mesh = spare;
                spare = shown;
                previous = old;
                fadeStart = System.nanoTime();
            } else {
                mesh.upload(geometry.data(), geometry.puffs());
            }
            current = geometry;
        } catch (RuntimeException e) {
            if (!loggedFailure) {
                loggedFailure = true;
                Nimbus.LOGGER.error("Cloud band {} generation failed", spec.index(), e);
            }
        }
    }

    /** Whether a new window has heaps of another shape than the old one, not just another extent. */
    private static boolean reshaped(BandGeometry old, BandGeometry next) {
        CloudField.Request a = (CloudField.Request) old.key();
        CloudField.Request b = (CloudField.Request) next.key();
        return a.threshold() != b.threshold() || a.cloudBase() != b.cloudBase()
            || a.cumulusSize() != b.cumulusSize() || a.streetAxis() != b.streetAxis();
    }

    /** Weight of the current window, 0 to 1 over a cross-fade; 1 when none runs. */
    public float fade() {
        if (previous == null) {
            return 1.0f;
        }
        float t = (System.nanoTime() - fadeStart) / 1.0e9f / FADE_SECONDS;
        return t >= 1.0f ? 1.0f : t * t * (3.0f - 2.0f * t);
    }

    /** The window that fades out, or null when no cross-fade runs. */
    @Nullable
    public BandGeometry previous() {
        return previous;
    }

    /** Mesh of {@link #previous}. */
    public CloudMesh previousMesh() {
        return spare;
    }

    private boolean stale(int anchorX, int anchorZ, int radius, float threshold, float cloudBase, float heapSize) {
        BandGeometry g = current;
        if (g == null) {
            return true;
        }
        CloudField.Request built = (CloudField.Request) g.key();
        return g.anchorX() != anchorX || g.anchorZ() != anchorZ || built.radius() != radius
            || built.cloudBase() != cloudBase || built.cumulusSize() != heapSize
            || CoverModel.needsRebuild(threshold, g.threshold());
    }

    public BandSpec spec() {
        return spec;
    }

    public CloudMesh mesh() {
        return mesh;
    }

    @Override
    public void close() {
        mesh.close();
        spare.close();
        current = null;
        previous = null;
        // A running generation finishes on its own; its result is simply dropped.
        pending = null;
    }
}
