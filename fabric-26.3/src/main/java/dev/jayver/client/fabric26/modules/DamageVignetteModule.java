package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Clean peripheral pulse warning when local player health drops below threshold.
 */
public final class DamageVignetteModule extends ClientModule {

    public DamageVignetteModule() {
        super("damage_vignette", "Low Health Vignette",
                "Renders a clean peripheral pulse when your health drops below the configured threshold.",
                ModuleCategory.COMBAT);
        settings().defineInt("thresholdHp", 6, 2, 16);
        settings().defineColor("color", 0xFFEF4444);
        settings().defineInt("intensity", 55, 10, 100);
        settings().defineBoolean("pulse", true);
    }

    public int thresholdHp() {
        return settings().getInt("thresholdHp");
    }

    public int colorRgb() {
        return settings().getColor("color") & 0x00FFFFFF;
    }

    public float intensity() {
        return settings().getInt("intensity") / 100.0f;
    }

    public boolean pulse() {
        return settings().getBoolean("pulse");
    }
}
