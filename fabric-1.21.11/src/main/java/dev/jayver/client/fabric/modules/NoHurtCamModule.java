package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;

/**
 * No Hurt Cam — disables the damage camera tilt (and the death tilt) so taking
 * a hit never swings the view. The {@code GameRendererMixin} cancels
 * {@code tiltViewWhenHurt} while this module is enabled.
 */
public final class NoHurtCamModule extends ClientModule {

    public NoHurtCamModule() {
        super("no_hurt_cam", "No Hurt Cam",
                "Disables the damage camera tilt");
    }
}
