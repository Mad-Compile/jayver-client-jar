package dev.jayver.client.core.telemetry;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;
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
 * <p>From the ring the engine derives 100% real FPS ({@code count * 1e9 / sum}),
 * 1% low FPS, average frame time, GC pause delta and JVM heap usage. Snapshot
 * computation reuses thread-local scratch buffers and a cached list of
 * {@link GarbageCollectorMXBean}s so snapshots allocate zero temporary arrays.</p>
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
    private final ThreadLocal<Scratch> scratchLocal;

    private static final class Scratch {
        final long[] newest;
        final long[] sorted;

        Scratch(int capacity) {
            this.newest = new long[capacity];
            this.sorted = new long[capacity];
        }
    }

    public FrameTelemetryEngine() {
        this(DEFAULT_CAPACITY, DEFAULT_LOOKBACK_NANOS, defaultGcTimeMillisSupplier());
    }

    /**
     * @param capacity             ring capacity in frames (rounded up to a power of two, minimum 16)
     * @param fpsLookbackNanos     nanoseconds of history included in a snapshot window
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
        final int cap = this.capacity;
        this.scratchLocal = ThreadLocal.withInitial(() -> new Scratch(cap));
    }

    /**
     * Records one frame duration. Safe to call from any thread; never blocks.
     *
     * @param durationNanos frame duration in nanoseconds (negative values are clamped to 0)
     */
    public void recordFrame(long durationNanos) {
        long value = Math.max(0L, durationNanos);
        long position = enqueuePosition.getAndIncrement();
        int index = (int) (position & mask);
        sequences.set(index, position);
        durations.set(index, value);
        sequences.set(index, position + 1);
    }

    /**
     * Computes a real, uninflated snapshot of the recent frame window using
     * reusable thread-local scratch buffers (zero array allocations per call).
     */
    public TelemetrySnapshot snapshot() {
        Scratch scratch = scratchLocal.get();
        int count = collectWindow(scratch.newest);

        double fps = 0.0;
        double fps1PctLow = 0.0;
        double frameTimeMs = 0.0;

        if (count > 0) {
            long sum = 0L;
            long[] newest = scratch.newest;
            long[] sorted = scratch.sorted;
            for (int i = 0; i < count; i++) {
                long d = newest[i];
                sum += d;
                sorted[i] = d;
            }
            frameTimeMs = sum / (double) count / 1_000_000.0;
            if (sum > 0L) {
                fps = count * 1_000_000_000.0 / sum;
                fps1PctLow = computeOnePercentLow(sorted, count);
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
     * 1% low FPS: mean of the slowest {@code max(1, n / 100)} frame times in
     * the window, inverted back to FPS. Sorts only {@code [0, count)} in place.
     */
    private static double computeOnePercentLow(long[] sorted, int count) {
        Arrays.sort(sorted, 0, count);
        int slowCount = Math.max(1, count / 100);
        long slowSum = 0L;
        for (int i = count - slowCount; i < count; i++) {
            slowSum += sorted[i];
        }
        if (slowSum <= 0L) {
            return 0.0;
        }
        return slowCount * 1_000_000_000.0 / slowSum;
    }

    /**
     * Collects the newest valid slots within the lookback window directly into
     * {@code dest} without allocating. Returns the number of collected frames.
     */
    private int collectWindow(long[] dest) {
        long end = enqueuePosition.get();
        long start = Math.max(0L, end - capacity);

        int collected = 0;
        long accumulated = 0L;
        for (long position = end - 1; position >= start; position--) {
            int index = (int) (position & mask);
            long sequence = sequences.get(index);
            if (sequence != position + 1) {
                continue;
            }
            long value = durations.get(index);
            if (sequences.get(index) != sequence) {
                continue;
            }
            if (collected > 0 && accumulated + value > lookbackNanos) {
                break;
            }
            dest[collected++] = value;
            accumulated += value;
            if (accumulated >= lookbackNanos) {
                break;
            }
        }
        return collected;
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
        // Cache bean list once — ManagementFactory.getGarbageCollectorMXBeans() allocates every call.
        final List<GarbageCollectorMXBean> beans = List.copyOf(ManagementFactory.getGarbageCollectorMXBeans());
        final int beanCount = beans.size();
        return () -> {
            long total = 0L;
            for (int i = 0; i < beanCount; i++) {
                long time = beans.get(i).getCollectionTime();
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
