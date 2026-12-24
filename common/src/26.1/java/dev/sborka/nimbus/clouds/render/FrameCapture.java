package dev.sborka.nimbus.clouds.render;

import java.util.IdentityHashMap;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Since 26.1 the level projection is uploaded from GameRenderer and fog color is a renderLevel argument. */
public final class FrameCapture {
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Map<Object, Matrix4f> PROJECTIONS = new IdentityHashMap<>();
    private static final float[] FOG_COLOR = new float[3];

    private FrameCapture() {}

    /**
     * Remembers the matrix uploaded to a specific projection buffer slice. Iris uploads its shadow and hand
     * projections through other buffers during the level render; keying by slice keeps them from replacing the
     * level projection that the clouds must draw with.
     */
    public static void captureProjection(Object bufferSlice, Matrix4f projection) {
        Matrix4f saved = PROJECTIONS.get(bufferSlice);
        if (saved == null) {
            saved = new Matrix4f();
            PROJECTIONS.put(bufferSlice, saved);
        }
        saved.set(projection);
        PROJECTION.set(projection);
    }

    public static void captureFog(Vector4f fogColor) {
        FOG_COLOR[0] = fogColor.x;
        FOG_COLOR[1] = fogColor.y;
        FOG_COLOR[2] = fogColor.z;
    }

    /** The matrix most recently uploaded to the projection buffer RenderSystem is currently using. */
    public static Matrix4f projection(Object activeBuffer) {
        Matrix4f captured = activeBuffer == null ? null : PROJECTIONS.get(activeBuffer);
        return captured != null ? captured : PROJECTION;
    }

    static float[] fogColor() {
        return FOG_COLOR;
    }
}
