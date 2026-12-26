package dev.jayver.client.core.telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdaptiveStabilizerTest {

    @Test
    void stepsDownUnderLoadAndClampsAtFloor() {
        AdaptiveStabilizer stabilizer = new AdaptiveStabilizer();
        assertEquals(1.0, stabilizer.qualityFactor());

        double afterOne = stabilizer.update(60, 120, true);
        assertTrue(afterOne < 1.0, "expected quality factor to decrease under target floor");

        for (int i = 0; i < 20; i++) {
            stabilizer.update(30, 120, true);
        }
        assertEquals(0.45, stabilizer.qualityFactor(), 1e-6);
        assertTrue(stabilizer.scaleParticleCap(1000) >= 150);
        assertEquals(28.0, stabilizer.scaleDistance(50.0, 28.0), 1e-6);
    }

    @Test
    void hysteresisHoldsInsideDeadbandAndRecoversAboveMargin() {
        AdaptiveStabilizer stabilizer = new AdaptiveStabilizer();
        double lowered = stabilizer.update(80, 120, true);
        assertTrue(lowered < 1.0);

        // Inside deadband [120, 135): should not oscillate upward.
        double deadband = stabilizer.update(134, 120, true);
        assertEquals(lowered, deadband, 1e-6);

        // At/above recovery threshold (targetFloor + 15 = 135): steps smoothly back toward 1.0.
        double recovering = stabilizer.update(135, 120, true);
        assertTrue(recovering > lowered);

        for (int i = 0; i < 20; i++) {
            stabilizer.update(200, 120, true);
        }
        assertEquals(1.0, stabilizer.qualityFactor(), 1e-6);
    }

    @Test
    void disablingOrZeroTelemetryResetsToFullQuality() {
        AdaptiveStabilizer stabilizer = new AdaptiveStabilizer();
        stabilizer.update(50, 144, true);
        assertTrue(stabilizer.qualityFactor() < 1.0);

        assertEquals(1.0, stabilizer.update(50, 144, false), 1e-6);
        stabilizer.update(50, 144, true);
        assertEquals(1.0, stabilizer.update(0, 144, true), 1e-6);
    }
}
