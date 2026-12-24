package dev.sborka.nimbus.clouds.render;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Since 1.21.6 projection and fog live in GPU buffers; the level render mixin keeps a CPU copy of both. */
public final class FrameCapture {
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final float[] FOG_COLOR = new float[3];

    private FrameCapture() {}

    public static void capture(Matrix4f projection, Vector4f fogColor) {
        PROJECTION.set(projection);
        FOG_COLOR[0] = fogColor.x;
        FOG_COLOR[1] = fogColor.y;
        FOG_COLOR[2] = fogColor.z;
    }

    public static Matrix4f projection() {
        return PROJECTION;
    }

    static float[] fogColor() {
        return FOG_COLOR;
    }
}
