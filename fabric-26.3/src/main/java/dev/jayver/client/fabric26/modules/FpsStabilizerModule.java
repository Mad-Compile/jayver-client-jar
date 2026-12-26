package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Adaptive 1% low FPS stabilizer plus smart unfocused/minimized framerate caps.
 */
public final class FpsStabilizerModule extends ClientModule {

    public FpsStabilizerModule() {
        super("fps_stabilizer", "FPS Stabilizer",
                "Protects 1% lows by trimming particle & distance budgets during dips and caps idle/minimized FPS.",
                ModuleCategory.PERFORMANCE);
        settings().defineChoice("targetFloor", "120", "60", "120", "144", "240");
        settings().defineBoolean("autoTrim", true);
        settings().defineInt("unfocusedFpsCap", 30, 5, 60);
        settings().defineInt("minimizedFpsCap", 15, 1, 30);
        setEnabled(true);
    }

    public int targetFloor() {
        try {
            return Integer.parseInt(settings().getString("targetFloor"));
        } catch (NumberFormatException ignored) {
            return 120;
        }
    }

    public boolean autoTrim() {
        return settings().getBoolean("autoTrim");
    }

    public int unfocusedFpsCap() {
        return settings().getInt("unfocusedFpsCap");
    }

    public int minimizedFpsCap() {
        return settings().getInt("minimizedFpsCap");
    }
}
