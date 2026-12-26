package dev.jayver.client.fabric;

import dev.jayver.client.core.pvp.CpsTracker;
import org.lwjgl.glfw.GLFW;

/**
 * Zero-allocation rolling one-second left/right click counter wrapper (Yarn 1.21.11 GLFW).
 */
public final class ClickTracker {

    private final CpsTracker tracker = new CpsTracker();

    public void click(int button) {
        long now = System.nanoTime();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            tracker.recordLeft(now);
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            tracker.recordRight(now);
        }
    }

    public int leftCps() {
        return tracker.leftCps(System.nanoTime());
    }

    public int rightCps() {
        return tracker.rightCps(System.nanoTime());
    }
}
