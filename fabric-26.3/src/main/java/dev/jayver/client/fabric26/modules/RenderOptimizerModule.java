package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;

/**
 * Granular visual cost reducers for shadows, distant glints, sign text, block-break debris, and sky/clouds.
 */
public final class RenderOptimizerModule extends ClientModule {

    public RenderOptimizerModule() {
        super("render_optimizer", "Render Optimizer",
                "Fine-grained switches to cut entity shadows, distant enchantment glints, sign text, break debris and heavy sky/clouds.",
                ModuleCategory.PERFORMANCE);
        settings().defineBoolean("disableEntityShadows", true);
        settings().defineBoolean("distantGlintCull", true);
        settings().defineInt("glintDistance", 24, 8, 64);
        settings().defineBoolean("signTextCull", true);
        settings().defineInt("signDistance", 20, 8, 48);
        settings().defineBoolean("blockBreakParticleCull", false);
        settings().defineBoolean("fastSkyClouds", false);
        setEnabled(true);
    }

    public boolean disableEntityShadows() {
        return settings().getBoolean("disableEntityShadows");
    }

    public boolean distantGlintCull() {
        return settings().getBoolean("distantGlintCull");
    }

    public double glintDistance() {
        return settings().getInt("glintDistance");
    }

    public boolean signTextCull() {
        return settings().getBoolean("signTextCull");
    }

    public double signDistance() {
        return settings().getInt("signDistance");
    }

    public boolean blockBreakParticleCull() {
        return settings().getBoolean("blockBreakParticleCull");
    }

    public boolean fastSkyClouds() {
        return settings().getBoolean("fastSkyClouds");
    }
}
