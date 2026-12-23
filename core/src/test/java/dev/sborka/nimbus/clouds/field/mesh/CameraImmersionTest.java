package dev.sborka.nimbus.clouds.field.mesh;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CameraImmersionTest {
    /** One fully grown puff: centre (0, 200, 0), half size 10. */
    private static BandGeometry oneCube() {
        PuffWriter writer = new PuffWriter(1, 0, 0);
        writer.beginChunk();
        writer.beginHeap(0.0f, 200.0f, 0.0f, 20.0f, 1.0f, 0.0f, 0.5f);
        writer.puff(0.0f, 200.0f, 0.0f, 9.0f, 9.0f, 9.0f, 1.0f, 0.0f);
        writer.endChunk();
        return writer.finish(0, 0, 0, 256.0f, 0.0f, "test");
    }

    @Test
    void deepInsideIsFullHaze() {
        BandGeometry g = oneCube();
        float[] data = g.data();
        float value = CameraImmersion.of(g, data[0], data[1], data[2], 0.0f, 0.0f);
        assertEquals(1.0f, value, 0.01f);
    }

    @Test
    void farOutsideIsClear() {
        assertEquals(0.0f, CameraImmersion.of(oneCube(), 100.0f, 200.0f, 0.0f, 0.0f, 0.0f));
    }

    @Test
    void cubeThatHasNotGrownDoesNotHaze() {
        assertEquals(0.0f, CameraImmersion.of(oneCube(), 0.0f, 200.0f, 0.0f, -2.0f, 0.0f));
    }
}
