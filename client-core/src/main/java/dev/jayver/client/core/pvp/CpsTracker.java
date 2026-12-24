package dev.jayver.client.core.pvp;

/**
 * Zero-allocation rolling one-second click counter backed by fixed-size ring
 * buffers for left and right mouse buttons.
 */
public final class CpsTracker {

    private static final long WINDOW_NANOS = 1_000_000_000L;
    private static final int CAPACITY = 128;

    private final long[] left = new long[CAPACITY];
    private int leftHead;
    private int leftSize;

    private final long[] right = new long[CAPACITY];
    private int rightHead;
    private int rightSize;

    public void recordLeft(long nowNanos) {
        pruneLeft(nowNanos);
        if (leftSize == CAPACITY) {
            leftHead = (leftHead + 1) % CAPACITY;
            leftSize--;
        }
        int tail = (leftHead + leftSize) % CAPACITY;
        left[tail] = nowNanos;
        leftSize++;
    }

    public void recordRight(long nowNanos) {
        pruneRight(nowNanos);
        if (rightSize == CAPACITY) {
            rightHead = (rightHead + 1) % CAPACITY;
            rightSize--;
        }
        int tail = (rightHead + rightSize) % CAPACITY;
        right[tail] = nowNanos;
        rightSize++;
    }

    public int leftCps(long nowNanos) {
        pruneLeft(nowNanos);
        return leftSize;
    }

    public int rightCps(long nowNanos) {
        pruneRight(nowNanos);
        return rightSize;
    }

    private void pruneLeft(long nowNanos) {
        long cutoff = nowNanos - WINDOW_NANOS;
        while (leftSize > 0 && left[leftHead] < cutoff) {
            leftHead = (leftHead + 1) % CAPACITY;
            leftSize--;
        }
    }

    private void pruneRight(long nowNanos) {
        long cutoff = nowNanos - WINDOW_NANOS;
        while (rightSize > 0 && right[rightHead] < cutoff) {
            rightHead = (rightHead + 1) % CAPACITY;
            rightSize--;
        }
    }
}
