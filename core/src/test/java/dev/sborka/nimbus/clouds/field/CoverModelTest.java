package dev.sborka.nimbus.clouds.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CoverModelTest {
    @Test
    void defaultMultipliersKeepThePicture() {
        for (float cover = 0.35f; cover <= 1.0f; cover += 0.05f) {
            assertEquals(cover, CoverModel.scaleCover(cover, 1.0f));
            float threshold = CoverModel.threshold(cover, 0.1f);
            assertEquals(threshold, CoverModel.adjustForAmount(threshold, 1.0f));
        }
    }

    @Test
    void coverMultiplierScalesAndClamps() {
        assertEquals(0.75f, CoverModel.scaleCover(0.5f, 1.5f));
        assertEquals(0.25f, CoverModel.scaleCover(0.5f, 0.5f));
        assertEquals(1.0f, CoverModel.scaleCover(0.8f, 2.0f));
    }

    @Test
    void heapAmountMovesCoverageInTheExpectedDirection() {
        float threshold = CoverModel.threshold(0.5f, 0.0f);
        assertTrue(CoverModel.adjustForAmount(threshold, 1.5f) < threshold);
        assertTrue(CoverModel.adjustForAmount(threshold, 0.5f) > threshold);
    }
}
