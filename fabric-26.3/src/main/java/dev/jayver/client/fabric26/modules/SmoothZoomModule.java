package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

/**
 * Smooth Zoom — eased exponential FOV zoom with scroll-wheel adjustment and
 * scaled mouse sensitivity. Exact base FOV and sensitivity restore on release.
 */
public final class SmoothZoomModule extends ClientModule {

    private volatile boolean held;
    private double currentFov = -1.0;
    private double activeFactor = -1.0;
    private double lastVanillaFov = 70.0;
    private long lastNanos;
    private double baseSensitivity = -1.0;

    public SmoothZoomModule() {
        super("smooth_zoom", "Smooth Zoom",
                "Smooth FOV zoom with scroll-wheel zoom adjustment and sensitivity scaling.",
                ModuleCategory.MOVEMENT);
        settings().defineDouble("zoomFactor", 0.35, 0.10, 0.80);
        settings().defineDouble("zoomSensitivity", 0.55, 0.10, 1.00);
        settings().defineBoolean("scrollZoom", true);
    }

    public void setHeld(boolean value) {
        if (value && !held) {
            activeFactor = settings().getDouble("zoomFactor");
        } else if (!value && held) {
            activeFactor = -1.0;
        }
        held = value;
    }

    public boolean isHeld() {
        return held && isEnabled();
    }

    /** Adjusts the active zoom factor from mouse wheel input while zooming. */
    public boolean handleScroll(double amountY) {
        if (!isEnabled() || !held || !settings().getBoolean("scrollZoom") || amountY == 0.0) {
            return false;
        }
        double current = activeFactor > 0.0 ? activeFactor : settings().getDouble("zoomFactor");
        double next = amountY > 0 ? current * 0.86 : current / 0.86;
        activeFactor = Math.max(0.08, Math.min(0.85, next));
        return true;
    }

    public float computeFov(float vanillaFov) {
        long now = System.nanoTime();
        double dt = lastNanos == 0L ? 0.016 : Math.min(0.1, (now - lastNanos) / 1.0e9);
        lastNanos = now;
        lastVanillaFov = vanillaFov;

        double factor = activeFactor > 0.0 ? activeFactor : settings().getDouble("zoomFactor");
        double target = (held && isEnabled()) ? vanillaFov * factor : vanillaFov;
        if (currentFov < 0.0) {
            currentFov = vanillaFov;
        }
        double k = 1.0 - Math.exp(-dt * 12.0);
        currentFov += (target - currentFov) * k;
        if (Math.abs(target - currentFov) < 0.05) {
            currentFov = target;
        }
        return (float) currentFov;
    }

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
        activeFactor = -1.0;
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
