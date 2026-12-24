package dev.jayver.client.fabric26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.keybinds.BindMode;
import dev.jayver.client.core.keybinds.Keybind;
import dev.jayver.client.core.keybinds.KeybindManager;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.fabric26.freelook.FreelookState;
import dev.jayver.client.fabric26.screen.JayverHudEditorScreen;
import dev.jayver.client.fabric26.screen.JayverOverlayScreen;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.Set;

/**
 * Jayver keybinds (MC 26.3 SDL3): syncs global binds with Minecraft's
 * {@link KeyMapping} registry and handles per-module keyboard/mouse toggle &
 * hold binds with optional action-bar feedback.
 */
public final class JayverKeybinds {

    private static KeyMapping overlay;
    private static KeyMapping hudEditor;
    private static KeyMapping zoom;
    private static KeyMapping freelook;
    private static KeyMapping snaplook;

    private static final Set<String> heldModuleBinds = new HashSet<>();

    private JayverKeybinds() {
    }

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.withDefaultNamespace("jayver"));
        overlay = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.overlay", InputConstants.KEY_RSHIFT, category));
        hudEditor = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.hud_editor", InputConstants.UNKNOWN.getValue(), category));
        zoom = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.zoom", InputConstants.KEY_C, category));
        freelook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.freelook", InputConstants.KEY_LALT, category));
        snaplook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.snaplook", InputConstants.KEY_V, category));
    }

    /** Applies all persisted global binds into Minecraft's KeyMapping registry. */
    public static void syncFromManager(KeybindManager manager) {
        if (overlay == null || manager == null) {
            return;
        }
        overlay.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_MENU)));
        hudEditor.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_HUD_EDITOR)));
        zoom.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_ZOOM)));
        freelook.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_FREELOOK)));
        snaplook.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_SNAPLOOK)));
        KeyMapping.resetMapping();
    }

    /** Handles raw key/mouse press & release edges for per-module binds and mouse-bound globals. */
    public static void onRawInput(Minecraft client, JayverClientState state, int canonicalCode, boolean isMouse, boolean pressed) {
        if (client == null || state == null || client.gui.screen() != null) {
            return;
        }
        KeybindManager km = state.keybinds();
        for (ClientModule module : state.registry().all()) {
            if (KeybindManager.isGlobalBackedModule(module.id())) {
                continue;
            }
            String bindId = KeybindManager.moduleBindId(module.id());
            Keybind bind = km.get(bindId);
            if (!bind.isBound() || bind.mouse() != isMouse || bind.code() != canonicalCode) {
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
                        client.player.sendOverlayMessage(Component.literal(
                                module.name() + ": " + (module.isEnabled() ? "\u00a7aON" : "\u00a77OFF")));
                    }
                }
            }
        }
    }

    public static void tick(Minecraft client, JayverClientState state) {
        while (overlay.consumeClick()) {
            client.gui.setScreen(new JayverOverlayScreen());
        }
        while (hudEditor.consumeClick()) {
            client.gui.setScreen(new JayverHudEditorScreen(null));
        }

        // Smooth Zoom.
        Keybind zoomBind = state.keybinds().get(KeybindManager.GLOBAL_ZOOM);
        if (zoomBind.mode() == BindMode.TOGGLE) {
            while (zoom.consumeClick()) {
                if (state.zoomModule().isEnabled()) {
                    state.zoomModule().setHeld(!state.zoomModule().isHeld());
                }
            }
        } else {
            state.zoomModule().setHeld(state.zoomModule().isEnabled() && zoom.isDown());
        }

        // Freelook.
        boolean freelookToggle = state.freelookModule().isToggleMode()
                || state.keybinds().get(KeybindManager.GLOBAL_FREELOOK).mode() == BindMode.TOGGLE;
        boolean freelookWanted;
        if (freelookToggle) {
            while (freelook.consumeClick()) {
                if (state.freelookModule().isEnabled()) {
                    state.freelookModule().flipToggleLatch();
                }
            }
            freelookWanted = state.freelookModule().isEnabled() && state.freelookModule().isToggleLatched();
        } else {
            freelookWanted = state.freelookModule().isEnabled() && freelook.isDown();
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

        // Snaplook (180° rear view).
        boolean snapWanted = state.snaplookModule().isEnabled() && snaplook.isDown();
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

    public static KeyMapping overlay() {
        return overlay;
    }

    public static KeyMapping hudEditor() {
        return hudEditor;
    }

    public static KeyMapping zoom() {
        return zoom;
    }

    public static KeyMapping freelook() {
        return freelook;
    }

    public static KeyMapping snaplook() {
        return snaplook;
    }
}
