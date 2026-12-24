package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class NoHurtCamModule extends ClientModule {

    public NoHurtCamModule() {
        super("no_hurt_cam", "No Hurt Cam",
                "Scale down or completely remove the camera tilt when taking damage.",
                ModuleCategory.COMBAT);
        settings().defineInt("intensity", 0, 0, 100);
    }

    /** Returns tilt multiplier in [0.0, 1.0]. */
    public float tiltScale() {
        return isEnabled() ? settings().getInt("intensity") / 100.0f : 1.0f;
    }
}
