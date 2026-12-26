package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class CustomHitboxesModule extends ClientModule {

    public CustomHitboxesModule() {
        super("custom_hitboxes", "Custom Hitboxes",
                "Clean entity hitboxes with separate colors for players, projectiles and items.",
                ModuleCategory.COMBAT);
        settings().defineBoolean("players", true);
        settings().defineColor("playerColor", 0xFF4ADE80);
        settings().defineBoolean("projectiles", true);
        settings().defineColor("projectileColor", 0xFFFBBF24);
        settings().defineBoolean("items", true);
        settings().defineColor("itemColor", 0xFF38BDF8);
        settings().defineBoolean("eyeHeightLine", true);
        settings().defineBoolean("lookVector", true);
    }
}
