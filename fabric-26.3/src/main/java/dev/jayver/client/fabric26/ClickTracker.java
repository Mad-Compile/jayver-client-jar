package dev.jayver.client.fabric26;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Rolling one-second left/right click counters for the CPS HUD widget.
 *
 * <p>GLFW callbacks run on the render thread, so a plain deque is enough;
 * counts are trimmed lazily on read.</p>
 */
public final class ClickTracker {

    private static final long WINDOW_NANOS = 1_000_000_000L;

    private final Deque<Long> left = new ArrayDeque<>();
    private final Deque<Long> right = new ArrayDeque<>();

    /** Records a press of a GLFW button code (0 = LMB, 1 = RMB). */
    public void click(int button) {
        long now = System.nanoTime();
        if (button == 0) {
            left.addLast(now);
        } else if (button == 1) {
            right.addLast(now);
        }
    }

    public int leftCps() {
        return count(left);
    }

    public int rightCps() {
        return count(right);
    }

    private static int count(Deque<Long> clicks) {
        long cutoff = System.nanoTime() - WINDOW_NANOS;
        while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) {
            clicks.removeFirst();
        }
        return clicks.size();
    }
}
