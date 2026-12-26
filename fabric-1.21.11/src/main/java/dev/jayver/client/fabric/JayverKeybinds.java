package dev.jayver.client.fabric;

import dev.jayver.client.core.keybinds.BindMode;
import dev.jayver.client.core.keybinds.Keybind;
import dev.jayver.client.core.keybinds.KeybindManager;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.fabric.freelook.FreelookState;
import dev.jayver.client.fabric.screen.JayverHudEditorScreen;
import dev.jayver.client.fabric.screen.JayverOverlayScreen;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

/**
 * Jayver keybinds (Yarn 1.21.11 GLFW): syncs global binds with Minecraft's
 * {@link KeyBinding} registry and handles per-module keyboard/mouse toggle &
 * hold binds with optional action-bar feedback.
 */
public final class JayverKeybinds {

    private static KeyBinding overlay;
    private static KeyBinding hudEditor;
    private static KeyBinding zoom;
    private static KeyBinding freelook;
    private static KeyBinding snaplook;

    private static final Set<String> heldModuleBinds = new HashSet<>();

    private JayverKeybinds() {
    }

    public static void register() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.ofVanilla("jayver"));
        overlay = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.overlay", GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        hudEditor = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.hud_editor", InputUtil.UNKNOWN_KEY.getCode(), category));
        zoom = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.zoom", GLFW.GLFW_KEY_C, category));
        freelook = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.freelook", GLFW.GLFW_KEY_LEFT_ALT, category));
        snaplook = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jayver.snaplook", GLFW.GLFW_KEY_V, category));
    }

    private static InputUtil.Key toInputKey(Keybind bind) {
        if (bind == null || !bind.isBound()) {
            return InputUtil.UNKNOWN_KEY;
        }
        return bind.mouse()
                ? InputUtil.Type.MOUSE.createFromCode(bind.code())
                : InputUtil.Type.KEYSYM.createFromCode(bind.code());
    }

    public static void syncFromManager(KeybindManager manager) {
        if (overlay == null || manager == null) {
            return;
        }
        overlay.setBoundKey(toInputKey(manager.get(KeybindManager.GLOBAL_MENU)));
        hudEditor.setBoundKey(toInputKey(manager.get(KeybindManager.GLOBAL_HUD_EDITOR)));
        zoom.setBoundKey(toInputKey(manager.get(KeybindManager.GLOBAL_ZOOM)));
        freelook.setBoundKey(toInputKey(manager.get(KeybindManager.GLOBAL_FREELOOK)));
        snaplook.setBoundKey(toInputKey(manager.get(KeybindManager.GLOBAL_SNAPLOOK)));
        KeyBinding.updateKeysByCode();
    }

    public static void onRawInput(MinecraftClient client, JayverClientState state, int glfwCode, boolean isMouse, boolean pressed) {
        if (client == null || state == null || client.currentScreen != null) {
            return;
        }
        KeybindManager km = state.keybinds();
        for (ClientModule module : state.registry().all()) {
            if (KeybindManager.isGlobalBackedModule(module.id())) {
                continue;
            }
            String bindId = KeybindManager.moduleBindId(module.id());
            Keybind bind = km.get(bindId);
            if (!bind.isBound() || bind.mouse() != isMouse || bind.code() != glfwCode) {
                continue;
            }
            if (bind.mode() == BindMode.HOLD) {
                if (pressed) {
                    if (state.fairPlay().isLocked(module.id())) {
                        state.showNotice(state.fairPlay().notice());
                    } else if (!module.isEnabled()) {
                        module.setEnabled(true);
                        heldModuleBinds.add(module.id());
                    }
                } else if (heldModuleBinds.remove(module.id())) {
                    module.setEnabled(false);
                }
            } else if (pressed) {
                if (!module.isEnabled() && state.fairPlay().isLocked(module.id())) {
                    state.showNotice(state.fairPlay().notice());
                } else {
                    module.toggle();
                    state.save();
                    if (state.config().client.bindFeedback && client.player != null) {
                        client.player.sendMessage(Text.literal(
                                module.name() + ": " + (module.isEnabled() ? "\u00a7aON" : "\u00a77OFF")), true);
                    }
                }
            }
        }
    }

    public static void tick(MinecraftClient client, JayverClientState state) {
        while (overlay.wasPressed()) {
            client.setScreen(new JayverOverlayScreen());
        }
        while (hudEditor.wasPressed()) {
            client.setScreen(new JayverHudEditorScreen(null));
        }

        Keybind zoomBind = state.keybinds().get(KeybindManager.GLOBAL_ZOOM);
        if (zoomBind.mode() == BindMode.TOGGLE) {
            while (zoom.wasPressed()) {
                if (state.zoomModule().isEnabled()) {
                    state.zoomModule().setHeld(!state.zoomModule().isHeld());
                }
            }
        } else {
            state.zoomModule().setHeld(state.zoomModule().isEnabled() && zoom.isPressed());
        }

        boolean freelookToggle = state.freelookModule().isToggleMode()
                || state.keybinds().get(KeybindManager.GLOBAL_FREELOOK).mode() == BindMode.TOGGLE;
        boolean freelookWanted;
        if (freelookToggle) {
            while (freelook.wasPressed()) {
                if (state.freelookModule().isEnabled()) {
                    state.freelookModule().flipToggleLatch();
                }
            }
            freelookWanted = state.freelookModule().isEnabled() && state.freelookModule().isToggleLatched();
        } else {
            freelookWanted = state.freelookModule().isEnabled() && freelook.isPressed();
        }
        if (freelookWanted && !FreelookState.active()) {
            if (state.fairPlay().isLocked("freelook")) {
                state.showNotice(state.fairPlay().notice());
            } else {
                FreelookState.begin(client, state.freelookModule().sensitivity(), state.freelookModule().invertY());
            }
        } else if (!freelookWanted && FreelookState.active()) {
            FreelookState.end(client);
        }

        boolean snapWanted = state.snaplookModule().isEnabled() && snaplook.isPressed();
        if (snapWanted && !FreelookState.snaplookActive()) {
            if (state.fairPlay().isLocked("snaplook")) {
                state.showNotice(state.fairPlay().notice());
            } else {
                FreelookState.beginSnaplook(client);
            }
        } else if (!snapWanted && FreelookState.snaplookActive()) {
            FreelookState.endSnaplook(client);
        }
    }

    public static KeyBinding overlay() { return overlay; }
    public static KeyBinding hudEditor() { return hudEditor; }
    public static KeyBinding zoom() { return zoom; }
    public static KeyBinding freelook() { return freelook; }
    public static KeyBinding snaplook() { return snaplook; }
}
