package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class CustomCrosshairModule extends ClientModule {

    public CustomCrosshairModule() {
        super("custom_crosshair", "Custom Crosshair",
                "Pixel-crisp custom crosshair with target reach highlight and attack cooldown.",
                ModuleCategory.COMBAT);
        settings().defineChoice("style", "Cross", "Cross", "Dot", "T-Shape", "Circle");
        settings().defineInt("size", 4, 2, 12);
        settings().defineInt("thickness", 1, 1, 3);
        settings().defineInt("gap", 2, 0, 8);
        settings().defineBoolean("outline", true);
        settings().defineColor("color", 0xFFFFFFFF);
        settings().defineBoolean("targetHighlight", true);
        settings().defineColor("targetColor", 0xFF4ADE80);
    }
}
