package dev.jayver.client.fabric26;

import com.mojang.blaze3d.platform.InputConstants;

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

    /**
     * Records a press of a mouse button. MC 26.3 feeds SDL3 button codes
     * through {@code MouseButtonInfo}, so the LMB/RMB comparison must use the
     * game's own {@link InputConstants} constants — never raw {@code 0}/{@code 1}.
     */
    public void click(int button) {
        long now = System.nanoTime();
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            left.addLast(now);
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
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
