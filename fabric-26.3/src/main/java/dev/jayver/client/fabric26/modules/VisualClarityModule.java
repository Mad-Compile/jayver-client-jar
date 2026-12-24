package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

public final class VisualClarityModule extends ClientModule {

    public VisualClarityModule() {
        super("visual_clarity", "Visual Clarity",
                "Hide pumpkin blur, nausea/portal wobble and vignette. Keeps Blindness and Darkness.",
                ModuleCategory.VISUAL);
        settings().defineBoolean("hidePumpkin", true);
        settings().defineBoolean("hideNauseaPortal", true);
        settings().defineBoolean("hideVignette", true);
    }

    public boolean hidePumpkin() {
        return isEnabled() && settings().getBoolean("hidePumpkin");
    }

    public boolean hideNauseaPortal() {
        return isEnabled() && settings().getBoolean("hideNauseaPortal");
    }

    public boolean hideVignette() {
        return isEnabled() && settings().getBoolean("hideVignette");
    }
}
