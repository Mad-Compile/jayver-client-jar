package dev.jayver.client.core.telemetry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameTelemetryEngineTest {

    private static final long FOUR_MS = 4_000_000L;
    private static final long ONE_SECOND = 1_000_000_000L;
    private static final double EPS = 1e-6;

    private static FrameTelemetryEngine engine(int capacity, long lookback, AtomicLong gc) {
        return new FrameTelemetryEngine(capacity, lookback, gc::get);
    }

    @Test
    void computesFpsAndAverageFrameTimeFromRecordedFrames() {
        FrameTelemetryEngine telemetry = engine(128, ONE_SECOND, new AtomicLong(0));
        for (int i = 0; i < 100; i++) {
            telemetry.recordFrame(FOUR_MS); // 4 ms → 250 FPS
        }

        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertEquals(100, snapshot.sampleCount());
        assertEquals(250.0, snapshot.fps(), EPS);
        assertEquals(4.0, snapshot.frameTimeMs(), EPS);
    }

    @Test
    void onePercentLowInvertsTheSlowestOnePercentOfFrameTimes() {
        FrameTelemetryEngine telemetry = engine(128, ONE_SECOND, new AtomicLong(0));
        for (int i = 0; i < 99; i++) {
            telemetry.recordFrame(FOUR_MS);
        }
        telemetry.recordFrame(40_000_000L); // single 40 ms hitch

        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertEquals(100, snapshot.sampleCount());
        // Slowest 1% of 100 frames = the single 40 ms frame → 1 / 40 ms = 25 FPS.
        assertEquals(25.0, snapshot.fps1PctLow(), EPS);
        // Average stays dominated by the fast frames: (99*4 + 40)/100 = 4.36 ms.
        assertEquals(4.36, snapshot.frameTimeMs(), EPS);
    }

    @Test
    void ringBufferKeepsOnlyTheMostRecentFrames() {
        FrameTelemetryEngine telemetry = engine(16, 60_000_000_000L, new AtomicLong(0));
        for (int i = 0; i < 500; i++) {
            telemetry.recordFrame(FOUR_MS);
        }

        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertEquals(16, snapshot.sampleCount());
        assertEquals(16, telemetry.capacity());
    }

    @Test
    void wrapAroundOverwritesOldestFramesInsteadOfFreezing() {
        FrameTelemetryEngine telemetry = engine(128, ONE_SECOND, new AtomicLong(0));
        for (int i = 0; i < 128; i++) {
            telemetry.recordFrame(16_000_000L); // first batch: 16 ms → 62.5 FPS
        }
        for (int i = 0; i < 200; i++) {
            telemetry.recordFrame(FOUR_MS); // wraps past capacity200 times over
        }

        TelemetrySnapshot snapshot = telemetry.snapshot();

        // The snapshot must reflect the post-wrap frames (4 ms), not a frozen
        // copy of the initial batch — a ring that drops writes after `capacity`
        // frames would report 62.5 FPS forever.
        assertEquals(128, snapshot.sampleCount());
        assertEquals(250.0, snapshot.fps(), EPS);
        assertEquals(4.0, snapshot.frameTimeMs(), EPS);
    }

    @Test
    void lookbackWindowDropsFramesOlderThanOneSecond() {
        FrameTelemetryEngine telemetry = engine(256, 100_000_000L, new AtomicLong(0)); // 100 ms lookback
        for (int i = 0; i < 100; i++) {
            telemetry.recordFrame(FOUR_MS); // 25 frames fit into 100 ms
        }

        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertEquals(25, snapshot.sampleCount());
        assertEquals(250.0, snapshot.fps(), EPS);
    }

    @Test
    void gcPauseDeltaIsMeasuredBetweenSnapshots() {
        AtomicLong gcMillis = new AtomicLong(100);
        FrameTelemetryEngine telemetry = engine(16, ONE_SECOND, gcMillis);
        telemetry.recordFrame(FOUR_MS);

        TelemetrySnapshot first = telemetry.snapshot();
        assertEquals(0L, first.gcPauseDeltaMs()); // baseline established at construction

        gcMillis.set(150);
        TelemetrySnapshot second = telemetry.snapshot();
        assertEquals(50L, second.gcPauseDeltaMs());
    }

    @Test
    void heapUsageIsReportedInMegabytes() {
        FrameTelemetryEngine telemetry = new FrameTelemetryEngine();
        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertTrue(snapshot.heapMaxMb() > 0, "heap max should be reported");
        assertTrue(snapshot.heapUsedMb() >= 0, "heap used should be non-negative");
        assertTrue(snapshot.heapUsedMb() <= snapshot.heapMaxMb(), "used cannot exceed max");
    }

    @Test
    void zeroDurationFramesNeverProduceInfiniteFps() {
        FrameTelemetryEngine telemetry = engine(16, ONE_SECOND, new AtomicLong(0));
        for (int i = 0; i < 10; i++) {
            telemetry.recordFrame(0L);
        }

        TelemetrySnapshot snapshot = telemetry.snapshot();

        assertEquals(10, snapshot.sampleCount());
        assertEquals(0.0, snapshot.fps(), EPS);
        assertEquals(0.0, snapshot.frameTimeMs(), EPS);
        assertEquals(0.0, snapshot.fps1PctLow(), EPS);
    }

    @Test
    void concurrentProducersNeverCorruptTheRing() throws InterruptedException {
        int threads = 4;
        int perThread = 5_000;
        FrameTelemetryEngine telemetry = engine(1024, ONE_SECOND, new AtomicLong(0));
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        List<Thread> workers = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            Thread worker = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        telemetry.recordFrame(FOUR_MS + i);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
            worker.setDaemon(true);
            workers.add(worker);
            worker.start();
        }

        start.countDown();
        done.await();

        TelemetrySnapshot snapshot = telemetry.snapshot();
        assertTrue(snapshot.sampleCount() <= telemetry.capacity());
        assertTrue(snapshot.sampleCount() > 0);
        assertTrue(snapshot.fps() >= 0.0);
        assertTrue(snapshot.frameTimeMs() >= 0.0);
        for (Thread worker : workers) {
            worker.join(1_000);
        }
    }

    @Test
    void rejectsInvalidConstructionArguments() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new FrameTelemetryEngine(4, ONE_SECOND, () -> 0L));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new FrameTelemetryEngine(64, 10L, () -> 0L));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> new FrameTelemetryEngine(64, ONE_SECOND, null));
    }
}
