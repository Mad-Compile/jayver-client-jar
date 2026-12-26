package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Fullbright — forces the night-vision factor to 1.0 in the 26.3 lightmap
 * render state ({@code LightmapRenderStateExtractor#extract}, see
 * {@code LightmapMixin}) while enabled, giving constant full brightness.
 * Disabling restores vanilla behaviour immediately because the mixin simply
 * stops intervening (and forces one lightmap re-upload on each toggle).
 */
public final class FullbrightModule extends ClientModule {

    public FullbrightModule() {
        super("fullbright", "Fullbright",
                "Constant full brightness in dark caves, cleanly restored when disabled.",
                ModuleCategory.VISUAL);
    }
}
