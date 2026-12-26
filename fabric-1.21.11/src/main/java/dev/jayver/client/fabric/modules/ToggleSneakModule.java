package dev.jayver.client.fabric.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/**
 * Toggle Sneak — one tap of Shift latches sneaking; the next tap releases it.
 *
 * <p>Press edges come from the key handler's click counter
 * ({@code KeyBinding#wasPressed}), which stays observable even while we hold
 * the key down ourselves. Latching state is initialised from the current key
 * state on enable so the module stays in step with vanilla's own "toggle
 * sneak" option (a {@code StickyKeyBinding} that ignores
 * {@code setPressed(false)} while its toggle condition is active).</p>
 */
public final class ToggleSneakModule extends ClientModule {

    private boolean active;

    public ToggleSneakModule() {
        super("toggle_sneak", "Toggle Sneak",
                "Tap Shift once to latch sneaking and tap again to stand back up.",
                ModuleCategory.MOVEMENT);
    }

    /** Called once per client tick from {@code JayverClientState#tick}. */
    public void tick(MinecraftClient client) {
        if (client == null || client.options == null) {
            return;
        }
        KeyBinding shift = client.options.sneakKey;
        if (!isEnabled()) {
            active = false;
            return;
        }
        if (shift.wasPressed()) {
            active = !active;
        }
        if (active != shift.isPressed()) {
            shift.setPressed(active);
        }
    }

    /** {@code true} while the latch is holding sneak (for the HUD badge). */
    public boolean isLatched() {
        return isEnabled() && active;
    }

    @Override
    protected void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.options != null) {
            // Start from whatever vanilla currently believes (its own toggle
            // option may already have sneak latched).
            active = client.options.sneakKey.isPressed();
        }
    }

    @Override
    protected void onDisable() {
        active = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.options != null) {
            // Ignored while vanilla's toggle condition holds the key — which
            // is exactly the vanilla-consistent behaviour we want there.
            client.options.sneakKey.setPressed(false);
        }
    }
}
