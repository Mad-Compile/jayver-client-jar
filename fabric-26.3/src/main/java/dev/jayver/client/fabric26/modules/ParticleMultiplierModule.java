package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class ParticleMultiplierModule extends ClientModule {

    public ParticleMultiplierModule() {
        super("particle_multiplier", "Particle Multiplier",
                "Scale critical and sharpness hit particles from 1x to 5x for combo feedback.",
                ModuleCategory.COMBAT);
        settings().defineInt("multiplier", 2, 1, 5);
        settings().defineBoolean("alwaysCritSparks", false);
    }

    public int multiplier() {
        return isEnabled() ? settings().getInt("multiplier") : 1;
    }

    public boolean alwaysCritSparks() {
        return isEnabled() && settings().getBoolean("alwaysCritSparks");
    }
}
