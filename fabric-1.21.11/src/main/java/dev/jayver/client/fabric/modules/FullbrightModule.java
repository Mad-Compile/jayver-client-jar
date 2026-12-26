package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Fullbright — forces night-vision strength to 1.0 via the
 * {@code GameRenderer#getNightVisionStrength} mixin, giving constant full
 * brightness. Disabling restores vanilla behaviour immediately because the
 * mixin simply stops intervening.
 */
public final class FullbrightModule extends ClientModule {

    public FullbrightModule() {
        super("fullbright", "Fullbright",
                "Constant full brightness in dark caves, cleanly restored when disabled.",
                ModuleCategory.VISUAL);
    }
}
