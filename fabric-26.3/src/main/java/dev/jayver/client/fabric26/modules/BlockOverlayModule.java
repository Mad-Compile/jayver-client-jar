package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

import java.awt.Color;

/**
 * Crisp custom targeted block outline and optional subtle translucent face fill.
 */
public final class BlockOverlayModule extends ClientModule {

    public BlockOverlayModule() {
        super("block_overlay", "Block Overlay",
                "Replaces the default block outline with a crisp custom-colored wireframe and optional translucent fill.",
                ModuleCategory.COMBAT);
        settings().defineColor("color", 0xFF34D399);
        settings().defineInt("opacity", 90, 10, 100);
        settings().defineDouble("lineWidth", 2.0, 1.0, 5.0);
        settings().defineBoolean("fill", true);
        settings().defineInt("fillOpacity", 18, 0, 60);
        settings().defineBoolean("chroma", false);
    }

    public int effectiveOutlineColor() {
        int base = settings().getColor("color");
        if (settings().getBoolean("chroma")) {
            float hue = ((System.currentTimeMillis() % 4000L) / 4000.0f);
            base = Color.HSBtoRGB(hue, 0.65f, 1.0f);
        }
        int alpha = Math.round(settings().getInt("opacity") * 2.55f);
        return (clamp(alpha) << 24) | (base & 0x00FFFFFF);
    }

    public int effectiveFillColor() {
        int base = settings().getColor("color");
        if (settings().getBoolean("chroma")) {
            float hue = ((System.currentTimeMillis() % 4000L) / 4000.0f);
            base = Color.HSBtoRGB(hue, 0.65f, 1.0f);
        }
        int alpha = Math.round(settings().getInt("fillOpacity") * 2.55f);
        return (clamp(alpha) << 24) | (base & 0x00FFFFFF);
    }

    public float lineWidth() {
        return (float) settings().getDouble("lineWidth");
    }

    public boolean showFill() {
        return settings().getBoolean("fill") && settings().getInt("fillOpacity") > 0;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
