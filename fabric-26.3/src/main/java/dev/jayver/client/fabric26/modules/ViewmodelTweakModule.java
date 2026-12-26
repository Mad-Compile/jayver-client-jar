package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class ViewmodelTweakModule extends ClientModule {

    public ViewmodelTweakModule() {
        super("viewmodel_tweak", "Viewmodel Tweak",
                "Lower offhand shield position, scale offhand items, and toggle hand bobbing.",
                ModuleCategory.COMBAT);
        settings().defineInt("lowShield", 35, 0, 65);
        settings().defineBoolean("disableViewBob", false);
        settings().defineBoolean("disableHandBob", false);
        settings().defineDouble("offhandScale", 0.85, 0.40, 1.20);
        settings().defineDouble("offhandYOffset", -0.10, -0.40, 0.20);
    }
}
