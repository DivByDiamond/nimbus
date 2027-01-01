package dev.sborka.nimbus.clouds.render;

import java.io.IOException;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * Everything of the cloud renderer that talks to a graphics API. {@link CloudRenderer} decides what to draw, a backend
 * decides how. All methods run on the render thread.
 */
public interface CloudBackend extends AutoCloseable {
    /** Null when clouds can be drawn on this machine, else why not. */
    @Nullable
    String unavailableReason();

    /** Whether the loaded resources no longer fit the settings or the context and have to be loaded again. */
    boolean outdated();

    /** (Re)creates the programs; call {@link #close} first when they already exist. */
    void load(ResourceManager manager) throws IOException;

    /**
     * Makes the cloud targets fit the screen.
     *
     * @param width  target width in pixels
     * @param height target height in pixels
     * @return false when they cannot be created
     */
    boolean resize(int width, int height);

    /** A new, empty mesh for one band. */
    CloudMesh createMesh();

    /** Opens a frame; meshes may be uploaded after this. */
    void beginFrame();

    /** Draws the clouds of one frame into the scene. */
    void draw(CloudFrame frame);

    /** Whether the backend prepares offscreen targets now and composites later into an already open pass. */
    default boolean deferred() {
        return false;
    }

    /** Forces immediate rendering into the game target (for the improved-transparency OIT path). */
    default void setDirect(boolean direct) {
    }

    /** Composites the last deferred frame into the game's open pass. */
    default void composite(Object renderPass) {
    }

    /** Whether the passes honour {@link CloudFrame.Band#weight}, so two windows of a band can cross-fade. */
    default boolean crossFades() {
        return false;
    }

    /** Distance in blocks that far terrain (Distant Horizons) drew to in the last frame, 0 without it. */
    default int distantReach() {
        return 0;
    }

    /** Whether far terrain keeps the game's fog off, so fog banks cannot be seen. */
    default boolean terrainFogRemoved() {
        return false;
    }

    /** Restores the state the game expects; called after every {@link #beginFrame}, also when drawing failed. */
    void endFrame();

    /** Short name of the code path in use, for logs. */
    String name();

    /** Device and API version, for bug reports. */
    String description();

    /** Smoothed GPU time of the clouds in milliseconds, negative before the first measurement. */
    double gpuMillis();

    /** Releases everything but the meshes, which their owners close. */
    @Override
    void close();
}
