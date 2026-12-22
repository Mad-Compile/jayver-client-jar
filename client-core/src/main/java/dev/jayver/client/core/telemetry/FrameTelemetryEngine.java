package dev.jayver.client.core.telemetry;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.LongSupplier;

/**
 * Lock-free, bounded frame telemetry engine.
 *
 * <p>Frame durations (nanoseconds) are recorded into a bounded ring buffer using a
 * Vyukov-style MPMC sequence stamp: every slot carries a sequence number that is only
 * published after the value has been written, so a concurrent snapshot never observes
 * a torn or half-written slot, and no locks are ever taken on the render thread.</p>
 *
 * <p>From the ring the engine derives real-time FPS, 1% low FPS, average frame time,
 * GC pause delta and JVM heap usage — all cheap enough to sample once per frame and
 * read once per second.</p>
 */
public final class FrameTelemetryEngine {

    /** Default ring capacity (frames). Rounded up to a power of two. */
    public static final int DEFAULT_CAPACITY = 4096;
    /** Default FPS lookback window: one second of frame history. */
    public static final long DEFAULT_LOOKBACK_NANOS = 1_000_000_000L;

    private static final long MIN_LOOKBACK_NANOS = 1_000_000L;

    private final int capacity;
    private final int mask;
    private final AtomicLongArray sequences;
    private final AtomicLongArray durations;
    private final AtomicLong enqueuePosition = new AtomicLong();

    private final long lookbackNanos;
    private final LongSupplier gcTimeMillisSupplier;
    private final AtomicLong lastGcMillis;

    private final Runtime runtime = Runtime.getRuntime();

    public FrameTelemetryEngine() {
        this(DEFAULT_CAPACITY, DEFAULT_LOOKBACK_NANOS, defaultGcTimeMillisSupplier());
    }

    /**
     * @param capacity            ring capacity in frames (rounded up to a power of two, minimum 16)
     * @param fpsLookbackNanos    nanoseconds of history included in a snapshot window
     * @param gcTimeMillisSupplier cumulative GC time source, in milliseconds
     */
    public FrameTelemetryEngine(int capacity, long fpsLookbackNanos, LongSupplier gcTimeMillisSupplier) {
        if (capacity < 16) {
            throw new IllegalArgumentException("capacity must be >= 16, got " + capacity);
        }
        if (fpsLookbackNanos < MIN_LOOKBACK_NANOS) {
            throw new IllegalArgumentException("fpsLookbackNanos must be >= " + MIN_LOOKBACK_NANOS);
        }
        if (gcTimeMillisSupplier == null) {
            throw new NullPointerException("gcTimeMillisSupplier");
        }
        this.capacity = nextPowerOfTwo(capacity);
        this.mask = this.capacity - 1;
        this.sequences = new AtomicLongArray(this.capacity);
        this.durations = new AtomicLongArray(this.capacity);
        for (int i = 0; i < this.capacity; i++) {
            this.sequences.set(i, i);
        }
        this.lookbackNanos = fpsLookbackNanos;
        this.gcTimeMillisSupplier = gcTimeMillisSupplier;
        this.lastGcMillis = new AtomicLong(gcTimeMillisSupplier.getAsLong());
    }

    /**
     * Records one frame duration. Safe to call from any thread; never blocks.
     *
     * @param durationNanos frame duration in nanoseconds (negative values are clamped to 0)
     */
    public void recordFrame(long durationNanos) {
        long value = Math.max(0L, durationNanos);
        // Claim the next monotonic position: on wrap-around the oldest slot is
        // simply overwritten (there is no consumer to release slots for us).
        long position = enqueuePosition.getAndIncrement();
        int index = (int) (position & mask);
        // Seqlock publication: the in-progress marker (the raw claim position)
        // can never equal a published value (position + 1) for the same slot,
        // so a concurrent snapshot either sees the previous complete frame or
        // skips this slot — never a torn payload.
        sequences.set(index, position);
        durations.set(index, value);
        sequences.set(index, position + 1);
    }

    /**
     * Computes a snapshot of the recent frame window.
     *
     * <p>The window contains the newest frames whose cumulative duration fits into the
     * configured lookback (at least one frame, at most the whole ring).</p>
     */
    public TelemetrySnapshot snapshot() {
        long[] window = copyWindow();
        int count = window.length;

        double fps = 0.0;
        double fps1PctLow = 0.0;
        double frameTimeMs = 0.0;

        if (count > 0) {
            long sum = 0L;
            for (long duration : window) {
                sum += duration;
            }
            frameTimeMs = sum / (double) count / 1_000_000.0;
            if (sum > 0L) {
                fps = count * 1_000_000_000.0 / sum;
                fps1PctLow = computeOnePercentLow(window);
            }
        }

        long gcMillis = gcTimeMillisSupplier.getAsLong();
        long previousGcMillis = lastGcMillis.getAndSet(gcMillis);
        long gcDelta = Math.max(0L, gcMillis - previousGcMillis);

        long heapUsed = runtime.totalMemory() - runtime.freeMemory();
        return new TelemetrySnapshot(
                fps,
                fps1PctLow,
                frameTimeMs,
                gcDelta,
                heapUsed / (1024L * 1024L),
                runtime.maxMemory() / (1024L * 1024L),
                count);
    }

    /**
     * 1% low FPS: the mean of the slowest {@code max(1, n / 100)} frame times in the
     * window, inverted back to frames per second. Mirrors the standard benchmarking
     * definition of a "1% low".
     */
    private static double computeOnePercentLow(long[] window) {
        long[] sorted = window.clone();
        Arrays.sort(sorted);
        int slowCount = Math.max(1, sorted.length / 100);
        long slowSum = 0L;
        for (int i = sorted.length - slowCount; i < sorted.length; i++) {
            slowSum += sorted[i];
        }
        if (slowSum <= 0L) {
            return 0.0;
        }
        return slowCount * 1_000_000_000.0 / slowSum;
    }

    /**
     * Copies the newest frames that fit into the lookback window, oldest first.
     */
    private long[] copyWindow() {
        long end = enqueuePosition.get();
        long start = Math.max(0L, end - capacity);

        // First pass: collect valid slots newest-to-oldest within the lookback.
        long[] scratch = new long[(int) (end - start)];
        int collected = 0;
        long accumulated = 0L;
        for (long position = end - 1; position >= start; position--) {
            int index = (int) (position & mask);
            long sequence = sequences.get(index);
            if (sequence != position + 1) {
                continue; // slot in-progress or overwritten mid-snapshot; skip
            }
            long value = durations.get(index);
            if (sequences.get(index) != sequence) {
                continue; // writer wrapped the slot while we read it; skip
            }
            if (collected > 0 && accumulated + value > lookbackNanos) {
                break;
            }
            scratch[collected++] = value;
            accumulated += value;
            if (accumulated >= lookbackNanos) {
                break;
            }
        }
        if (collected == 0) {
            return new long[0];
        }
        long[] window = new long[collected];
        for (int i = 0; i < collected; i++) {
            window[i] = scratch[collected - 1 - i]; // reverse to chronological order
        }
        return window;
    }

    /** Number of frames currently held by the ring (diagnostic). */
    public int size() {
        long end = enqueuePosition.get();
        return (int) Math.min(end, capacity);
    }

    public int capacity() {
        return capacity;
    }

    private static LongSupplier defaultGcTimeMillisSupplier() {
        return () -> {
            long total = 0L;
            for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
                long time = bean.getCollectionTime();
                if (time > 0L) {
                    total += time;
                }
            }
            return total;
        };
    }

    private static int nextPowerOfTwo(int value) {
        int result = Integer.highestOneBit(value);
        if (result < value) {
            result <<= 1;
        }
        return Math.max(16, result);
    }
}
