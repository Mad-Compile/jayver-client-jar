package dev.jayver.client.fabric;

import dev.jayver.client.fabric.freelook.FreelookState;
import dev.jayver.client.fabric.screen.JayverOverlayScreen;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Jayver keybinds: Right Shift opens the overlay, C holds Smooth Zoom and
 * V holds Freelook while the module is enabled.
 */
public final class JayverKeybinds {

    private static KeyBinding overlay;
    private static KeyBinding zoom;
    private static KeyBinding freelook;

    private JayverKeybinds() {
    }

    public static void register() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.ofVanilla("jayver"));
        overlay = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.overlay", GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoom = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.zoom", GLFW.GLFW_KEY_C, category));
        freelook = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.freelook", GLFW.GLFW_KEY_V, category));
    }

    /** Polled once per client tick from {@link JayverClientState#tick}. */
    public static void tick(MinecraftClient client, JayverClientState state) {
        while (overlay.wasPressed()) {
            client.setScreen(new JayverOverlayScreen());
        }

        // Smooth Zoom — held key drives the eased FOV target.
        boolean zoomHeld = state.zoomModule().isEnabled() && zoom.isPressed();
        state.zoomModule().setHeld(zoomHeld);

        // Freelook — held key orbits the camera; fair-play locks it quietly.
        boolean freelookWanted = state.freelookModule().isEnabled() && freelook.isPressed();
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

    public static KeyBinding overlay() {
        return overlay;
    }

    public static KeyBinding zoom() {
        return zoom;
    }

    public static KeyBinding freelook() {
        return freelook;
    }
}
