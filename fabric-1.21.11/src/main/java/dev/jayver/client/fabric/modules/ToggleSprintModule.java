package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/**
 * Toggle Sprint — auto-sprint while moving forward. While enabled the vanilla
 * sprint key is kept depressed whenever W is held (and sneak is not), so every
 * vanilla sprint rule (hunger, collisions, server packets) still applies.
 * Releasing W, toggling the module off, or sneaking stops the sprint.
 */
public final class ToggleSprintModule extends ClientModule {

    public ToggleSprintModule() {
        super("toggle_sprint", "Toggle Sprint",
                "Automatically sprints while moving forward without holding the sprint key.",
                ModuleCategory.MOVEMENT);
    }

    /** Called once per client tick from {@code JayverClientState#tick}. */
    public void tick(MinecraftClient client) {
        if (!isEnabled() || client == null || client.player == null || client.options == null) {
            return;
        }
        // Guarded on !isPressed() so this is a no-op when the vanilla "toggle
        // sprint" option is active (StickyKeyBinding.setPressed(true) would
        // flip the state there — only ever nudging it from off to on is safe).
        if (client.options.forwardKey.isPressed()
                && !client.options.sneakKey.isPressed()
                && !client.options.sprintKey.isPressed()) {
            client.options.sprintKey.setPressed(true);
        }
    }

    @Override
    protected void onDisable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.options != null) {
            client.options.sprintKey.setPressed(false);
        }
    }
}
