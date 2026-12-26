package dev.jayver.client.core.ui;

import java.util.HashMap;
import java.util.Map;

/**
 * Frame-rate-independent nanosecond motion engine using exponential smoothing
 * ({@code 1 - exp(-dt / tau)}) and cubic-bezier glides.
 *
 * <p>Canonical durations matching Jayver Client's tactile motion language:</p>
 * <ul>
 *   <li>Press: {@code 100ms} ({@code PRESS_TAU = 0.033s})</li>
 *   <li>Hover / Toggle: {@code 150ms} ({@code HOVER_TAU = 0.050s})</li>
 *   <li>Panel / Blur fade-in: {@code 300ms} ({@code PANEL_DURATION_NS})</li>
 * </ul>
 */
public final class MotionState {

    public static final double PRESS_TAU_SEC = 0.033;
    public static final double HOVER_TAU_SEC = 0.050;
    public static final long PANEL_DURATION_NS = 300_000_000L;

    private static final class Channel {
        float value;
        long lastNanos;
        boolean init;
    }

    private final Map<String, Channel> channels = new HashMap<>();
    private final long startNanos = System.nanoTime();

    /** Smoothly approaches {@code target} using exponential damping with time constant {@code tauSec}. */
    public float smooth(String key, float target, double tauSec, long nowNanos) {
        Channel ch = channels.get(key);
        if (ch == null) {
            ch = new Channel();
            channels.put(key, ch);
        }
        if (!ch.init) {
            ch.value = target;
            ch.lastNanos = nowNanos;
            ch.init = true;
            return ch.value;
        }
        double dt = Math.max(0.0, Math.min(0.25, (nowNanos - ch.lastNanos) / 1.0e9));
        ch.lastNanos = nowNanos;
        if (tauSec <= 0.0) {
            ch.value = target;
        } else {
            float factor = (float) (1.0 - Math.exp(-dt / tauSec));
            ch.value += (target - ch.value) * factor;
            if (Math.abs(target - ch.value) < 0.001f) {
                ch.value = target;
            }
        }
        return ch.value;
    }

    public float hover(String key, boolean hovered, long nowNanos) {
        return smooth("h:" + key, hovered ? 1.0f : 0.0f, HOVER_TAU_SEC, nowNanos);
    }

    public float press(String key, boolean pressed, long nowNanos) {
        return smooth("p:" + key, pressed ? 1.0f : 0.0f, PRESS_TAU_SEC, nowNanos);
    }

    /** 0..1 cubic-bezier eased fade-in over {@code 300ms} since construction. */
    public float panelFade(long nowNanos) {
        float raw = Math.max(0.0f, Math.min(1.0f, (nowNanos - startNanos) / (float) PANEL_DURATION_NS));
        return Ease.STANDARD.apply(raw);
    }
}
