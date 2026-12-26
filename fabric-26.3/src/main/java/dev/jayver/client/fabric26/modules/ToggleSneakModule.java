package dev.jayver.client.fabric26.modules;

import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleCategory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Toggle Sneak — one tap of Shift latches sneaking; the next tap releases it.
 *
 * <p>Press edges come from the key handler's click counter
 * ({@code KeyMapping#consumeClick}), which stays observable even while we hold
 * the key down ourselves. Latching state is initialised from the current key
 * state on enable so the module stays in step with vanilla's own "toggle
 * sneak" option (a {@code ToggleKeyMapping} that ignores {@code setDown(false)}
 * while its toggle condition is active).</p>
 */
public final class ToggleSneakModule extends ClientModule {

    private boolean active;

    public ToggleSneakModule() {
        super("toggle_sneak", "Toggle Sneak",
                "Tap Shift once to latch sneaking and tap again to stand back up.",
                ModuleCategory.MOVEMENT);
    }

    /** Called once per client tick from {@code JayverClientState#tick}. */
    public void tick(Minecraft client) {
        if (client == null || client.options == null) {
            return;
        }
        KeyMapping shift = client.options.keyShift;
        if (!isEnabled()) {
            active = false;
            return;
        }
        if (shift.consumeClick()) {
            active = !active;
        }
        if (active != shift.isDown()) {
            shift.setDown(active);
        }
    }

    /** {@code true} while the latch is holding sneak (for the HUD badge). */
    public boolean isLatched() {
        return isEnabled() && active;
    }

    @Override
    protected void onEnable() {
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            // Start from whatever vanilla currently believes (its own toggle
            // option may already have sneak latched).
            active = client.options.keyShift.isDown();
        }
    }

    @Override
    protected void onDisable() {
        active = false;
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            // Ignored while vanilla's toggle condition holds the key — which
            // is exactly the vanilla-consistent behaviour we want there.
            client.options.keyShift.setDown(false);
        }
    }
}
