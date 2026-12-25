package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Client-side fair-play combat feedback near the crosshair: bow charge arc,
 * remaining arrow count, shield disable indicator, and totem pop flash.
 */
public final class BowIndicatorModule extends ClientModule {

    private long totemFlashUntilMs;

    public BowIndicatorModule() {
        super("bow_indicator", "Combat Indicators",
                "Shows a clean bow charge arc, arrow count near the crosshair, shield cooldown bar and totem pop flash.",
                ModuleCategory.COMBAT);
        settings().defineBoolean("bowChargeArc", true);
        settings().defineBoolean("arrowCount", true);
        settings().defineBoolean("shieldCooldown", true);
        settings().defineBoolean("totemFlash", true);
        settings().defineColor("accentColor", 0xFF34D399);
    }

    public boolean bowChargeArc() {
        return settings().getBoolean("bowChargeArc");
    }

    public boolean arrowCount() {
        return settings().getBoolean("arrowCount");
    }

    public boolean shieldCooldown() {
        return settings().getBoolean("shieldCooldown");
    }

    public boolean totemFlash() {
        return settings().getBoolean("totemFlash");
    }

    public int accentColor() {
        return settings().getColor("accentColor");
    }

    public void triggerTotemFlash() {
        this.totemFlashUntilMs = System.currentTimeMillis() + 550L;
    }

    public float totemFlashAlpha() {
        if (!isEnabled() || !totemFlash()) {
            return 0.0f;
        }
        long rem = totemFlashUntilMs - System.currentTimeMillis();
        if (rem <= 0L) {
            return 0.0f;
        }
        return Math.min(1.0f, rem / 550.0f);
    }
}
