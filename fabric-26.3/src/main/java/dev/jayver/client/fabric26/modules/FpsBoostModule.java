package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Master performance preset & GPU/CPU fast-path controller.
 */
public final class FpsBoostModule extends ClientModule {

    public FpsBoostModule() {
        super("fps_boost", "FPS Boost Engine",
                "High-throughput performance presets, smart texture animation throttling, chunk budgets and fast biome blend.",
                ModuleCategory.PERFORMANCE);
        settings().defineChoice("preset", "Competitive", "Balanced", "Competitive", "Ultra FPS");
        settings().defineBoolean("smartAnimations", true);
        settings().defineInt("chunkUploadBudget", 8, 2, 32);
        settings().defineBoolean("fastBiomeBlend", true);
        settings().defineInt("biomeBlendRadius", 1, 0, 2);
        setEnabled(true);
    }

    public String preset() {
        return settings().getString("preset");
    }

    public boolean smartAnimations() {
        return settings().getBoolean("smartAnimations");
    }

    public int chunkUploadBudget() {
        return settings().getInt("chunkUploadBudget");
    }

    public boolean fastBiomeBlend() {
        return settings().getBoolean("fastBiomeBlend");
    }

    public int biomeBlendRadius() {
        return settings().getInt("biomeBlendRadius");
    }
}
