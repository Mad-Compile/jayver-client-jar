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
 * hold binds, chat macros (1–4), quick waypoint creation, and action-bar feedback.
 */
public final class JayverKeybinds {

    private static KeyMapping overlay;
    private static KeyMapping hudEditor;
    private static KeyMapping zoom;
    private static KeyMapping freelook;
    private static KeyMapping snaplook;
    private static KeyMapping macro1;
    private static KeyMapping macro2;
    private static KeyMapping macro3;
    private static KeyMapping macro4;
    private static KeyMapping quickWaypoint;

    private static final Set<String> heldModuleBinds = new HashSet<>();

    private JayverKeybinds() {
    }

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.withDefaultNamespace("jayver"));
        int unknown = InputConstants.UNKNOWN.getValue();
        overlay = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.overlay", InputConstants.KEY_RSHIFT, category));
        hudEditor = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.hud_editor", unknown, category));
        zoom = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.zoom", InputConstants.KEY_C, category));
        freelook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.freelook", InputConstants.KEY_LALT, category));
        snaplook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.snaplook", InputConstants.KEY_V, category));
        macro1 = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.macro_1", unknown, category));
        macro2 = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.macro_2", unknown, category));
        macro3 = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.macro_3", unknown, category));
        macro4 = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.macro_4", unknown, category));
        quickWaypoint = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.jayver.waypoint_add", unknown, category));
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
        macro1.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_MACRO_1)));
        macro2.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_MACRO_2)));
        macro3.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_MACRO_3)));
        macro4.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_MACRO_4)));
        quickWaypoint.setKey(InputCodeMapper.toInputKey(manager.get(KeybindManager.GLOBAL_WAYPOINT_ADD)));
        KeyMapping.resetMapping();
    }

    /** Handles raw key/mouse press & release edges for per-module binds and mouse-bound actions. */
    public static void onRawInput(Minecraft client, JayverClientState state, int canonicalCode, boolean isMouse, boolean pressed) {
        if (client == null || state == null || client.gui.screen() != null) {
            return;
        }
        KeybindManager km = state.keybinds();

        // Dispatch mouse-bound macros / quick waypoint directly (KeyMapping handles keyboard presses in tick).
        if (isMouse && pressed) {
            if (matches(km.get(KeybindManager.GLOBAL_MACRO_1), canonicalCode, true)) {
                state.quickChatMacrosModule().dispatch(client, 1);
            } else if (matches(km.get(KeybindManager.GLOBAL_MACRO_2), canonicalCode, true)) {
                state.quickChatMacrosModule().dispatch(client, 2);
            } else if (matches(km.get(KeybindManager.GLOBAL_MACRO_3), canonicalCode, true)) {
                state.quickChatMacrosModule().dispatch(client, 3);
            } else if (matches(km.get(KeybindManager.GLOBAL_MACRO_4), canonicalCode, true)) {
                state.quickChatMacrosModule().dispatch(client, 4);
            } else if (matches(km.get(KeybindManager.GLOBAL_WAYPOINT_ADD), canonicalCode, true)) {
                addQuickWaypoint(client, state);
            }
        }

        for (ClientModule module : state.registry().all()) {
            if (KeybindManager.isGlobalBackedModule(module.id())) {
                continue;
            }
            String bindId = KeybindManager.moduleBindId(module.id());
            Keybind bind = km.get(bindId);
            if (!matches(bind, canonicalCode, isMouse)) {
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
        while (macro1.consumeClick()) {
            state.quickChatMacrosModule().dispatch(client, 1);
        }
        while (macro2.consumeClick()) {
            state.quickChatMacrosModule().dispatch(client, 2);
        }
        while (macro3.consumeClick()) {
            state.quickChatMacrosModule().dispatch(client, 3);
        }
        while (macro4.consumeClick()) {
            state.quickChatMacrosModule().dispatch(client, 4);
        }
        while (quickWaypoint.consumeClick()) {
            addQuickWaypoint(client, state);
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

    private static void addQuickWaypoint(Minecraft client, JayverClientState state) {
        if (client.player == null || client.level == null) {
            return;
        }
        if (state.fairPlay().isLocked("waypoints")) {
            state.showNotice(state.fairPlay().notice());
            return;
        }
        if (!state.waypointsModule().isEnabled()) {
            state.waypointsModule().setEnabled(true);
        }
        int x = client.player.getBlockX();
        int y = client.player.getBlockY();
        int z = client.player.getBlockZ();
        int count = state.config().waypoints.size() + 1;
        state.waypointsModule().addHere(client, state.config(), "Waypoint " + count,
                state.waypointsModule().defaultColor(), false);
        state.save();
        state.showNotice("Saved waypoint at " + x + ", " + y + ", " + z);
    }

    private static boolean matches(Keybind bind, int canonicalCode, boolean isMouse) {
        return bind != null && bind.isBound() && bind.mouse() == isMouse && bind.code() == canonicalCode;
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
