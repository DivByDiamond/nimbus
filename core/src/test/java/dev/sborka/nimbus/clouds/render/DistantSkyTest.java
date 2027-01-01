package dev.sborka.nimbus.clouds.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DistantSkyTest {
    @Test
    void drawDistanceFollowsTheFarTerrain() {
        assertEquals(1024, DistantSky.drawDistance(1024, 0, 6144));
        assertEquals(2048, DistantSky.drawDistance(2048, 1024, 6144));
        assertEquals(4096, DistantSky.drawDistance(1024, 4096, 6144));
        assertEquals(6144, DistantSky.drawDistance(1024, 16384, 6144));
        assertEquals(2048, DistantSky.drawDistance(2048, 16384, 1024));
    }

    @Test
    void terrainReachCountsOnlyTerrainPastTheClouds() {
        assertEquals(0, DistantSky.terrainReach(0, 512, 1024));
        assertEquals(4096, DistantSky.terrainReach(4096, 512, 1024));
        // Bobby: a render distance of 128 chunks.
        assertEquals(2048, DistantSky.terrainReach(0, 2048, 1024));
        assertEquals(0, DistantSky.terrainReach(0, 2048, 2048));
    }

    @Test
    void curvatureKeepsTheEdgeDropOfTheUsualRange() {
        float base = 1.0f / 28000.0f;
        assertEquals(base, DistantSky.curvature(base, 1024));
        assertEquals(base, DistantSky.curvature(base, 2048));
        float edgeDrop = 2048.0f * 2048.0f * base;
        assertEquals(edgeDrop, 4096.0f * 4096.0f * DistantSky.curvature(base, 4096), 1.0e-3f);
    }

    @Test
    void farPlaneCoversTheDrawDistance() {
        assertEquals(8192.0f, DistantSky.farPlane(8192.0f, 1024));
        assertTrue(DistantSky.farPlane(2048.0f, 4096) > 4096.0f * 1.2f);
    }

    @Test
    void depthRemapMovesTheNearAndFarPlanes() {
        for (boolean reversed : new boolean[] {false, true}) {
            float near = 0.05f;
            float far = 2048.0f;
            float newNear = 2.0f;
            float newFar = 7000.0f;
            float[] r = DistantSky.depthRemap(near, far, newNear, newFar, reversed);
            for (float d : new float[] {2.0f, 10.0f, 500.0f, 2048.0f, 7000.0f}) {
                float game = ndc(d, near, far, reversed);
                float cloud = r[0] * game + r[1];
                assertEquals(ndc(d, newNear, newFar, reversed), cloud, 2.0e-4f, "d " + d + " reversed " + reversed);
            }
        }
    }

    @Test
    void identityWhenThePlanesStay() {
        float[] r = DistantSky.depthRemap(0.05f, 2048.0f, 0.05f, 2048.0f, false);
        assertEquals(1.0f, r[0], 1.0e-5f);
        assertEquals(0.0f, r[1], 1.0e-5f);
    }

    @Test
    void identityForAnUnreadableProjection() {
        for (float[] r : new float[][] {
            DistantSky.depthRemap(0.05f, Float.POSITIVE_INFINITY, 2.0f, 7000.0f, false),
            DistantSky.depthRemap(0.05f, Float.NaN, 2.0f, 7000.0f, true),
            DistantSky.depthRemap(-0.05f, 2048.0f, 2.0f, 7000.0f, false)}) {
            assertEquals(1.0f, r[0]);
            assertEquals(0.0f, r[1]);
        }
    }

    /** NDC z of a perspective projection at eye depth d. */
    private static float ndc(float d, float near, float far, boolean reversed) {
        if (reversed) {
            return near * (far - d) / (d * (far - near));
        }
        return (far + near) / (far - near) - 2.0f * far * near / ((far - near) * d);
    }
}
