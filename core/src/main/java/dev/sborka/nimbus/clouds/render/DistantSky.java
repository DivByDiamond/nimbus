package dev.sborka.nimbus.clouds.render;

/**
 * Cloud range and depth mapping when far terrain (Distant Horizons LODs, or chunks kept by Bobby) reaches past the
 * cloud draw distance.
 * The clouds then reach as far as that terrain, sink less towards the horizon and get their own projection whose far
 * plane covers them; the composite maps their depth back to the game's projection.
 */
public final class DistantSky {
    /** Draw distance up to which the configured earth curvature applies unchanged. */
    static final float CURVATURE_DISTANCE = 2048.0f;
    /** Near plane of the cloud projection: the clouds dissolve within a few blocks of the camera anyway. */
    public static final float CLOUD_NEAR = 2.0f;

    private DistantSky() {}

    /**
     * Cloud draw distance.
     *
     * @param configured draw distance from the config
     * @param reach      distance of the far terrain in blocks, 0 without it
     * @param limit      longest draw distance next to far terrain
     */
    public static int drawDistance(int configured, int reach, int limit) {
        if (reach <= configured) {
            return configured;
        }
        return Math.max(configured, Math.min(reach, limit));
    }

    /**
     * How far the terrain reaches, in blocks, when it reaches past the configured cloud draw distance; 0 otherwise.
     *
     * @param distantTerrain reach of Distant Horizons terrain, 0 without it
     * @param renderDistance the game's render distance in blocks (raised by Bobby and similar mods)
     * @param configured     configured cloud draw distance
     */
    public static int terrainReach(int distantTerrain, int renderDistance, int configured) {
        int reach = Math.max(distantTerrain, renderDistance);
        return reach > configured ? reach : 0;
    }

    /**
     * Earth curvature for a draw distance: the drop at the edge of a long range stays what it is at 2048 blocks, so
     * far clouds still meet the horizon but no longer dive under the far terrain.
     */
    public static float curvature(float base, float drawDistance) {
        if (drawDistance <= CURVATURE_DISTANCE) {
            return base;
        }
        float ratio = CURVATURE_DISTANCE / drawDistance;
        return base * ratio * ratio;
    }

    /**
     * Far plane of the cloud projection: every cloud within the draw distance, up to the highest band, lies in front
     * of it.
     */
    public static float farPlane(float gameFar, float drawDistance) {
        return Math.max(gameFar, drawDistance * 1.25f + 1024.0f);
    }

    /**
     * Clip space remap from the game's projection to one with other near and far planes. Both map an eye depth d to
     * NDC z = alpha + beta / d, so the new NDC z is linear in the old one: z' = a z + b w in clip space. The result
     * {a, b} also maps back: z = (z' - b) / a.
     *
     * @param near     game near plane
     * @param far      game far plane
     * @param newNear  near plane of the new projection
     * @param newFar   far plane of the new projection
     * @param reversed true when near is NDC z 1 and far is NDC z 0, else near is -1 and far is 1
     */
    public static float[] depthRemap(float near, float far, float newNear, float newFar, boolean reversed) {
        if (!(near > 0.0f && far > near && newNear > 0.0f && newFar > newNear && Float.isFinite(far)
            && Float.isFinite(newFar))) {
            // A projection this cannot read (no far plane, odd matrix): keep the game's depth range.
            return new float[] {1.0f, 0.0f};
        }
        float zNear = reversed ? 1.0f : -1.0f;
        float zFar = reversed ? 0.0f : 1.0f;
        float beta = (zNear - zFar) / (1.0f / near - 1.0f / far);
        float alpha = zFar - beta / far;
        float newBeta = (zNear - zFar) / (1.0f / newNear - 1.0f / newFar);
        float newAlpha = zFar - newBeta / newFar;
        float a = newBeta / beta;
        return new float[] {a, newAlpha - alpha * a};
    }
}
