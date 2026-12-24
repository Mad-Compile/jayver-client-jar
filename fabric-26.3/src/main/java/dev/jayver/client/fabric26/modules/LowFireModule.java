package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class LowFireModule extends ClientModule {

    public LowFireModule() {
        super("low_fire", "Low Fire",
                "Lower the first-person fire overlay and hide it while Fire Resistance is active.",
                ModuleCategory.COMBAT);
        settings().defineInt("offset", 65, 0, 100);
        settings().defineBoolean("hideWithFireRes", true);
    }

    public int offsetPercent() {
        return settings().getInt("offset");
    }

    public boolean hideWithFireRes() {
        return settings().getBoolean("hideWithFireRes");
    }
}
