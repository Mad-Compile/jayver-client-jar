package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class HitColorModule extends ClientModule {

    public HitColorModule() {
        super("hit_color", "Hit Color",
                "Customize the damage flash tint color and opacity on hit entities.",
                ModuleCategory.COMBAT);
        settings().defineColor("color", 0xFFFF5555);
        settings().defineInt("opacity", 65, 0, 100);
        settings().defineBoolean("armorTint", true);
    }

    /** Returns the blended ARGB tint multiplying onto a hurt entity model. */
    public int tintArgb() {
        int color = settings().getColor("color");
        float a = settings().getInt("opacity") / 100.0f;
        int r = Math.round(255 + (((color >> 16) & 0xFF) - 255) * a);
        int g = Math.round(255 + (((color >> 8) & 0xFF) - 255) * a);
        int b = Math.round(255 + ((color & 0xFF) - 255) * a);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public boolean armorTint() {
        return settings().getBoolean("armorTint");
    }
}
