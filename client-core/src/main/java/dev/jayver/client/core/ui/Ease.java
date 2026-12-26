package dev.jayver.client.core.ui;

/**
 * Material 3 cubic-bezier easing for UI transitions (hover fades, control
 * slides). Pure math — no Minecraft dependencies, fully unit-testable.
 *
 * <p>The curve is evaluated with a bisection/Newton solve of the parametric
 * {@code x(s) = t} so {@link #apply(float)} is frame-rate independent: pass
 * elapsed/duration in, get the eased 0..1 value out.</p>
 */
public final class Ease {

    /** M3 EaseStandard — cubic-bezier(0.2, 0, 0, 1), ~200 ms. */
    public static final Ease STANDARD = new Ease(0.2f, 0.0f, 0.0f, 1.0f, 200);

    /** M3 EaseEmphasized — same curve held longer (~500 ms) for emphasis. */
    public static final Ease EMPHASIZED = new Ease(0.2f, 0.0f, 0.0f, 1.0f, 500);

    private final float x1;
    private final float y1;
    private final float x2;
    private final float y2;
    private final int durationMs;

    public Ease(float x1, float y1, float x2, float y2, int durationMs) {
        if (x1 < 0 || x1 > 1 || x2 < 0 || x2 > 1) {
            throw new IllegalArgumentException("control-point x must be in [0, 1]");
        }
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.durationMs = durationMs;
    }

    public int durationMs() {
        return durationMs;
    }

    /**
     * Eases a linear time progress into an eased value.
     *
     * @param t elapsed time as 0..1 (values outside are clamped)
     * @return eased progress in 0..1
     */
    public float apply(float t) {
        if (t <= 0f) {
            return 0f;
        }
        if (t >= 1f) {
            return 1f;
        }
        float s = solve(t);
        return bezier(s, y1, y2);
    }

    /** Solves {@code x(s) = t} for the parametric bezier (monotone x). */
    private float solve(float t) {
        float s = t;
        for (int i = 0; i < 8; i++) {
            float x = bezier(s, x1, x2) - t;
            if (Math.abs(x) < 1e-5f) {
                return s;
            }
            float d = derivative(s, x1, x2);
            if (Math.abs(d) < 1e-6f) {
                break;
            }
            s -= x / d;
        }
        // Bisection fallback keeps the result bounded even for odd curves.
        float low = 0f;
        float high = 1f;
        s = t;
        for (int i = 0; i < 24; i++) {
            float x = bezier(s, x1, x2);
            if (Math.abs(x - t) < 1e-5f) {
                return s;
            }
            if (x < t) {
                low = s;
            } else {
                high = s;
            }
            s = (low + high) / 2f;
        }
        return s;
    }

    private static float bezier(float s, float p1, float p2) {
        float inv = 1f - s;
        return 3f * inv * inv * s * p1 + 3f * inv * s * s * p2 + s * s * s;
    }

    private static float derivative(float s, float p1, float p2) {
        float inv = 1f - s;
        return 3f * inv * inv * p1 + 6f * inv * s * (p2 - p1) + 3f * s * s * (1f - p2);
    }

    /** Fast clamped cubic ease-out curve ({@code 1 - (1 - t)^3}). */
    public static float easeOutCubic(float t) {
        if (t <= 0f) {
            return 0f;
        }
        if (t >= 1f) {
            return 1f;
        }
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    /** Linear interpolation between two floats. */
    public static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    /** ARGB channel-wise interpolation between two colours. */
    public static int lerpColor(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = Math.round(lerp((from >>> 24) & 0xFF, (to >>> 24) & 0xFF, k));
        int r = Math.round(lerp((from >>> 16) & 0xFF, (to >>> 16) & 0xFF, k));
        int g = Math.round(lerp((from >>> 8) & 0xFF, (to >>> 8) & 0xFF, k));
        int b = Math.round(lerp(from & 0xFF, to & 0xFF, k));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
