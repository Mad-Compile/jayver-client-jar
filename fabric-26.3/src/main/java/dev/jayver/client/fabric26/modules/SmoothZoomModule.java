package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

/**
 * Smooth Zoom — hold C for an eased exponential FOV zoom with scaled mouse
 * sensitivity. The exact base FOV and sensitivity are restored on release.
 */
public final class SmoothZoomModule extends ClientModule {

    private volatile boolean held;
    private double currentFov = -1.0;
    private double lastVanillaFov = 70.0;
    private long lastNanos;
    private double baseSensitivity = -1.0;

    public SmoothZoomModule() {
        super("smooth_zoom", "Smooth Zoom", "Exponential FOV zoom with scaled sensitivity while C is held");
        settings().defineDouble("zoomFactor", 0.35, 0.10, 0.80);
        settings().defineDouble("zoomSensitivity", 0.55, 0.10, 1.00);
    }

    public void setHeld(boolean value) {
        held = value;
    }

    public boolean isHeld() {
        return held;
    }

    /**
     * Eases the current FOV toward the zoom target. Called from the
     * {@code Camera#calculateFov} mixin every rendered frame — the vanilla
     * hand/HUD FOV lives in the separate {@code calculateHudFov} path, which
     * stays undistorted (the old {@code changingFov=false} guard).
     */
    public float computeFov(float vanillaFov) {
        long now = System.nanoTime();
        double dt = lastNanos == 0L ? 0.016 : Math.min(0.1, (now - lastNanos) / 1.0e9);
        lastNanos = now;
        lastVanillaFov = vanillaFov;

        double target = (held && isEnabled())
                ? vanillaFov * settings().getDouble("zoomFactor")
                : vanillaFov;
        if (currentFov < 0.0) {
            currentFov = vanillaFov;
        }
        double k = 1.0 - Math.exp(-dt * 12.0);
        currentFov += (target - currentFov) * k;
        if (Math.abs(target - currentFov) < 0.05) {
            currentFov = target; // exact restore once settled
        }
        return (float) currentFov;
    }

    /**
     * Scales mouse sensitivity proportionally to the zoom while held and
     * writes back the exact captured base value once released.
     */
    public void tickSensitivity(Minecraft client) {
        if (client == null || client.options == null) {
            return;
        }
        OptionInstance<Double> sensitivity = client.options.sensitivity();
        boolean zooming = isEnabled() && held && currentFov > 0.0 && lastVanillaFov > 0.0;

        if (zooming) {
            if (baseSensitivity < 0.0) {
                baseSensitivity = sensitivity.get();
            }
            double zoomScale = currentFov / lastVanillaFov;
            double blend = settings().getDouble("zoomSensitivity");
            double scale = 1.0 - (1.0 - zoomScale) * blend;
            double next = Math.max(0.0, Math.min(1.0, baseSensitivity * scale));
            if (Math.abs(next - sensitivity.get()) > 1.0e-6) {
                sensitivity.set(next);
            }
        } else if (baseSensitivity >= 0.0) {
            sensitivity.set(baseSensitivity);
            baseSensitivity = -1.0;
        }
    }

    @Override
    protected void onDisable() {
        held = false;
        currentFov = -1.0;
        lastNanos = 0L;
        if (baseSensitivity >= 0.0) {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.options != null) {
                client.options.sensitivity().set(baseSensitivity);
            }
            baseSensitivity = -1.0;
        }
    }
}
