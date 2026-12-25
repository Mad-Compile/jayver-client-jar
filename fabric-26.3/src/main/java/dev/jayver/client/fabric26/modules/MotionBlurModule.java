package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Lightweight, Vulkan-safe velocity-scaled motion blur overlay that fades out
 * automatically inside GUIs and when FPS drops below the configured threshold.
 */
public final class MotionBlurModule extends ClientModule {

    private float lastYaw;
    private float lastPitch;
    private boolean hasPrev;
    private float smoothedVelocity;

    public MotionBlurModule() {
        super("motion_blur", "Motion Blur",
                "Smooth velocity-scaled camera motion blur veil; automatically disables in GUIs and low FPS.",
                ModuleCategory.VISUAL);
        settings().defineDouble("strength", 0.35, 0.1, 0.8);
        settings().defineInt("minFps", 45, 15, 120);
    }

    public double strength() {
        return settings().getDouble("strength");
    }

    public int minFps() {
        return settings().getInt("minFps");
    }

    public float updateVelocity(float yaw, float pitch, float dtSec) {
        if (!hasPrev) {
            lastYaw = yaw;
            lastPitch = pitch;
            hasPrev = true;
            return 0.0f;
        }
        float dy = wrapDegrees(yaw - lastYaw);
        float dp = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;
        float inst = (float) Math.hypot(dy, dp) / Math.max(0.004f, dtSec);
        float norm = Math.min(1.0f, inst / 420.0f);
        float alpha = 1.0f - (float) Math.exp(-dtSec / 0.065);
        smoothedVelocity += (norm - smoothedVelocity) * alpha;
        return smoothedVelocity;
    }

    public void reset() {
        hasPrev = false;
        smoothedVelocity = 0.0f;
    }

    private static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }
}
