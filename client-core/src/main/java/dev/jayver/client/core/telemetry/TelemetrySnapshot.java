package dev.jayver.client.core.telemetry;

/**
 * Immutable snapshot of {@link FrameTelemetryEngine} statistics at a point in time.
 *
 * @param fps            frames per second over the current lookback window
 * @param fps1PctLow     1% low FPS derived from the slowest 1% of frame times
 * @param frameTimeMs    average frame time of the window, in milliseconds
 * @param gcPauseDeltaMs GC pause time accumulated since the previous snapshot
 * @param heapUsedMb     JVM heap in use, megabytes
 * @param heapMaxMb      JVM heap maximum, megabytes
 * @param sampleCount    number of frames contained in the window
 */
public record TelemetrySnapshot(
        double fps,
        double fps1PctLow,
        double frameTimeMs,
        long gcPauseDeltaMs,
        long heapUsedMb,
        long heapMaxMb,
        int sampleCount) {
    public static final TelemetrySnapshot EMPTY = new TelemetrySnapshot(0.0, 0.0, 0.0, 0L, 0L, 0L, 0);
}
