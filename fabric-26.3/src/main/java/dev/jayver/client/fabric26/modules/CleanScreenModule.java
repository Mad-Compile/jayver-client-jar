package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Removes non-gameplay screen clutter overlays while preserving Blindness and Darkness.
 */
public final class CleanScreenModule extends ClientModule {

    public CleanScreenModule() {
        super("clean_screen", "Clean Screen",
                "Independently hide pumpkin blur, spyglass vignette, portal/nausea wobble, underwater overlay and red scoreboard numbers.",
                ModuleCategory.VISUAL);
        settings().defineBoolean("hidePumpkin", true);
        settings().defineBoolean("hideSpyglass", true);
        settings().defineBoolean("hidePortalNausea", true);
        settings().defineBoolean("hideUnderwater", false);
        settings().defineBoolean("hideScoreboardNumbers", false);
    }

    public boolean hidePumpkin() {
        return isEnabled() && settings().getBoolean("hidePumpkin");
    }

    public boolean hideSpyglass() {
        return isEnabled() && settings().getBoolean("hideSpyglass");
    }

    public boolean hidePortalNausea() {
        return isEnabled() && settings().getBoolean("hidePortalNausea");
    }

    public boolean hideUnderwater() {
        return isEnabled() && settings().getBoolean("hideUnderwater");
    }

    public boolean hideScoreboardNumbers() {
        return isEnabled() && settings().getBoolean("hideScoreboardNumbers");
    }
}
