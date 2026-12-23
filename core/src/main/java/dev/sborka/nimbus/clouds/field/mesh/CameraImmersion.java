package dev.sborka.nimbus.clouds.field.mesh;

import dev.sborka.nimbus.math.SkyMath;

/**
 * How far the camera is inside the cloud of one band, 0 outside to 1 well inside. Inside a cloud the ray march only
 * shows the inner faces of the neighbouring cubes, so the renderer covers them with haze.
 */
public final class CameraImmersion {
    /** Blocks outside a cube where the haze starts and blocks inside where it is complete. */
    private static final float OUTER = 5.0f;
    private static final float INNER = 3.0f;
    /** Mirror of the growth constants in clouds_puff.vsh. */
    private static final float EVOLVE = 0.07f;
    private static final float GROW_BAND = 0.16f;

    private CameraImmersion() {}

    /**
     * @param geometry drawn geometry of the band
     * @param x        camera X relative to the band window anchor, wind offset removed
     * @param y        camera world Y
     * @param z        camera Z relative to the band window anchor, wind offset removed
     * @param shift    live strength shift of the band
     * @param seconds  animation time, the same value the shader gets
     */
    public static float of(BandGeometry geometry, float x, float y, float z, float shift, float seconds) {
        float[] data = geometry.data();
        float best = 0.0f;
        for (ChunkBounds chunk : geometry.chunks()) {
            // Growth only shrinks cubes towards their heap, so a margin covers the slightly moved ones.
            float margin = OUTER + 16.0f;
            if (x < chunk.minX() - margin || x > chunk.maxX() + margin || y < chunk.minY() - margin
                || y > chunk.maxY() + margin || z < chunk.minZ() - margin || z > chunk.maxZ() + margin) {
                continue;
            }
            for (int p = chunk.start(); p < chunk.start() + chunk.count(); p++) {
                // Overlapping cubes add up, so a seam between two cubes is as hazy as their middle.
                best = 1.0f - (1.0f - best) * (1.0f - puff(data, p * PuffWriter.FLOATS_PER_PUFF, x, y, z, shift, seconds));
            }
        }
        return best;
    }

    private static float puff(float[] data, int i, float x, float y, float z, float shift, float seconds) {
        float seed = data[i + 7];
        float cycle = 180.0f + 180.0f * seed;
        float strength = data[i + 3] + shift
            + EVOLVE * (float) Math.sin(seconds * 2.0 * Math.PI / cycle + seed * 2.0 * Math.PI);
        float start = data[i + 15];
        float grow = (float) SkyMath.smoothstep(start, start + GROW_BAND, strength);
        if (grow < 0.01f) {
            return 0.0f;
        }
        float spread = 0.85f + 0.15f * grow;
        float rise = 0.80f + 0.20f * grow;
        float size = 0.70f + 0.30f * grow;
        float cx = data[i + 8] + (data[i] - data[i + 8]) * spread;
        float cy = data[i + 9] + (data[i + 1] - data[i + 9]) * rise;
        float cz = data[i + 10] + (data[i + 2] - data[i + 10]) * spread;
        // Cubes are axis aligned. Positive depth is inside the cube.
        float depth = Math.min(data[i + 4] * size - Math.abs(x - cx),
            Math.min(data[i + 5] * size - Math.abs(y - cy), data[i + 6] * size - Math.abs(z - cz)));
        return grow * (float) SkyMath.smoothstep(-OUTER, INNER, depth);
    }
}
