package dev.jayver.client.fabric26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.pvp.CpsTracker;

/**
 * Zero-allocation rolling one-second left/right click counter wrapper (MC 26.3 SDL3).
 */
public final class ClickTracker {

    private final CpsTracker tracker = new CpsTracker();

    public void click(int sdlButton) {
        long now = System.nanoTime();
        if (sdlButton == InputConstants.MOUSE_BUTTON_LEFT) {
            tracker.recordLeft(now);
        } else if (sdlButton == InputConstants.MOUSE_BUTTON_RIGHT) {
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
