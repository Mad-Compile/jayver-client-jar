package dev.jayver.client.core.telemetry;

/**
 * Pure-math adaptive FPS stabilizer driven by {@link FrameTelemetryEngine}
 * rolling 1% low snapshots.
 *
 * <p>When the rolling 1% low dips below the user's target floor, pressure
 * rises smoothly to trim particle caps and non-player entity/block-entity
 * distances. When headroom returns above the recovery band (hysteresis),
 * quality steps back up gradually without oscillation.</p>
 */
public final class AdaptiveStabilizer {

    private static final double MIN_FACTOR = 0.45;
    private static final double STEP_DOWN = 0.12;
    private static final double STEP_UP = 0.05;
    private static final double RECOVERY_MARGIN = 1.15;

    private double qualityFactor = 1.0;

    /** Updates quality factor from current 1% low FPS and target floor. */
    public double update(int fps1PctLow, int targetFloor, boolean enabled) {
        if (!enabled || targetFloor <= 0 || fps1PctLow <= 0) {
            qualityFactor = 1.0;
            return qualityFactor;
        }
        if (fps1PctLow < targetFloor) {
            double deficit = Math.min(1.0, (targetFloor - fps1PctLow) / (double) targetFloor);
            qualityFactor = Math.max(MIN_FACTOR, qualityFactor - STEP_DOWN * (0.5 + deficit));
        } else if (fps1PctLow >= targetFloor * RECOVERY_MARGIN) {
            qualityFactor = Math.min(1.0, qualityFactor + STEP_UP);
        }
        return qualityFactor;
    }

    public double qualityFactor() {
        return qualityFactor;
    }

    public int scaleParticleCap(int baseCap) {
        return Math.max(150, (int) Math.round(baseCap * qualityFactor));
    }

    public double scaleDistance(double baseDistance, double minDistance) {
        return Math.max(minDistance, baseDistance * qualityFactor);
    }

    public void reset() {
        qualityFactor = 1.0;
    }
}
