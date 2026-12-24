package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class DynamicFovModule extends ClientModule {

    public DynamicFovModule() {
        super("dynamic_fov", "Dynamic FOV",
                "Control FOV changes from sprinting, speed potions, bow draw and flying.",
                ModuleCategory.MOVEMENT);
        settings().defineBoolean("sprintFov", false);
        settings().defineDouble("sprintScale", 0.0, 0.0, 1.5);
        settings().defineBoolean("speedFov", false);
        settings().defineDouble("speedScale", 0.0, 0.0, 1.5);
        settings().defineBoolean("bowFov", true);
        settings().defineDouble("bowScale", 1.0, 0.0, 1.5);
        settings().defineBoolean("flyingFov", false);
        settings().defineDouble("flyingScale", 0.0, 0.0, 1.5);
    }

    /** Adjusts the delta away from 1.0 using the active movement/item modifier scales. */
    public float filterModifier(float vanillaMod, boolean sprinting, boolean hasSpeed, boolean usingBow, boolean flying) {
        if (!isEnabled()) {
            return vanillaMod;
        }
        double delta = vanillaMod - 1.0;
        if (Math.abs(delta) < 1e-4) {
            return 1.0f;
        }
        double scale = 1.0;
        if (usingBow) {
            scale = settings().getBoolean("bowFov") ? settings().getDouble("bowScale") : 0.0;
        } else if (flying) {
            scale = settings().getBoolean("flyingFov") ? settings().getDouble("flyingScale") : 0.0;
        } else if (hasSpeed) {
            scale = settings().getBoolean("speedFov") ? settings().getDouble("speedScale") : 0.0;
        } else if (sprinting) {
            scale = settings().getBoolean("sprintFov") ? settings().getDouble("sprintScale") : 0.0;
        }
        return (float) (1.0 + delta * scale);
    }
}
