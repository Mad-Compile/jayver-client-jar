package dev.jayver.client.fabric26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.freelook.FreelookState;
import dev.jayver.client.fabric26.screen.JayverOverlayScreen;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Jayver keybinds: Right Shift opens the overlay, C holds Smooth Zoom and
 * V holds Freelook while the module is enabled.
 */
public final class JayverKeybinds {

    private static KeyMapping overlay;
    private static KeyMapping zoom;
    private static KeyMapping freelook;

    private JayverKeybinds() {
    }

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.withDefaultNamespace("jayver"));
        // MC 26.3 no longer ships org.lwjgl.glfw on the mod classpath; the
        // game's own InputConstants keeps the stable GLFW-compatible keycodes.
        overlay = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.overlay", InputConstants.KEY_RSHIFT, category));
        zoom = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.zoom", InputConstants.KEY_C, category));
        freelook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.freelook", InputConstants.KEY_V, category));
    }

    /** Polled once per client tick from {@link JayverClientState#tick}. */
    public static void tick(Minecraft client, JayverClientState state) {
        while (overlay.consumeClick()) {
            client.gui.setScreen(new JayverOverlayScreen());
        }

        // Smooth Zoom — held key drives the eased FOV target.
        boolean zoomHeld = state.zoomModule().isEnabled() && zoom.isDown();
        state.zoomModule().setHeld(zoomHeld);

        // Freelook — held key orbits the camera; fair-play locks it quietly.
        boolean freelookWanted = state.freelookModule().isEnabled() && freelook.isDown();
        if (freelookWanted && !FreelookState.active()) {
            if (state.fairPlay().isLocked("freelook")) {
                state.showNotice(state.fairPlay().notice());
            } else {
                FreelookState.begin(client, state.freelookModule().sensitivity());
            }
        } else if (!freelookWanted && FreelookState.active()) {
            FreelookState.end(client);
        }
    }

    public static KeyMapping overlay() {
        return overlay;
    }

    public static KeyMapping zoom() {
        return zoom;
    }

    public static KeyMapping freelook() {
        return freelook;
    }
}
