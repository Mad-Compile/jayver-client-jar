package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;

/**
 * Low Fire — suppresses the first-person burning overlay so the centre of the
 * screen stays clear while on fire. The {@code ScreenEffectRendererMixin}
 * cancels only the fire quad submission; water, wall and item-popup overlays
 * are untouched.
 */
public final class LowFireModule extends ClientModule {

    public LowFireModule() {
        super("low_fire", "Low Fire",
                "Clears the first-person fire overlay while burning");
    }
}
