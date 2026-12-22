package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;

/**
 * Fullbright — forces the night-vision factor to 1.0 via the
 * {@code Lightmap#render} uniform hook (and the vanilla
 * {@code GameRenderer#getNightVisionScale} path) while enabled, giving
 * constant full brightness. Disabling restores vanilla behaviour immediately
 * because the mixins simply stop intervening.
 */
public final class FullbrightModule extends ClientModule {

    public FullbrightModule() {
        super("fullbright", "Fullbright", "Constant full brightness, cleanly restored on disable");
    }
}
