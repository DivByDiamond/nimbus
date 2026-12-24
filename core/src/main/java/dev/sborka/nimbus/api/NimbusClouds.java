package dev.sborka.nimbus.api;

import java.util.List;

/**
 * Client API for other mods: show your own cloud shapes instead of the generated sky. Shapes are fixed in the world
 * (the wind does not move them), drawn opaque and kept white from below, so pictures read well. Safe to call from any thread.
 *
 * <pre>{@code
 * NimbusClouds.show(List.of(new NimbusClouds.Box(0, 300, 0, 16, 4, 16)));
 * NimbusClouds.clear();
 * }</pre>
 */
public final class NimbusClouds {
    /** Most boxes one shape may have. */
    public static final int MAX_BOXES = 100_000;

    /**
     * An axis aligned cloud box.
     *
     * @param x     centre, world coordinates
     * @param sizeX full edge length in blocks, positive
     * @param shade 1 for a fully lit box, down to 0.4 for a shaded one; under 0.3 it is a dark storm cloud
     */
    public record Box(double x, double y, double z, float sizeX, float sizeY, float sizeZ, float shade) {
        public Box {
            if (!(sizeX > 0.0f && sizeY > 0.0f && sizeZ > 0.0f)) {
                throw new IllegalArgumentException("Cloud box sizes must be positive");
            }
        }

        /** A fully lit box. */
        public Box(double x, double y, double z, float sizeX, float sizeY, float sizeZ) {
            this(x, y, z, sizeX, sizeY, sizeZ, 1.0f);
        }
    }

    private static volatile List<Box> shape;

    private NimbusClouds() {}

    /** Replaces the generated clouds with these boxes until {@link #clear}. An empty list shows a clear sky. */
    public static void show(List<Box> boxes) {
        if (boxes.size() > MAX_BOXES) {
            throw new IllegalArgumentException("Too many cloud boxes: " + boxes.size());
        }
        shape = List.copyOf(boxes);
    }

    /** Brings the generated clouds back. */
    public static void clear() {
        shape = null;
    }

    /** The shown shape, or null while the generated clouds are drawn. Each {@link #show} returns a new instance. */
    public static List<Box> shape() {
        return shape;
    }
}
