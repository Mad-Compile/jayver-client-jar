package dev.jayver.client.core.keybinds;

import dev.jayver.client.core.config.JayverConfig;
import dev.jayver.client.core.modules.ClientModule;
import dev.jayver.client.core.modules.ModuleRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Central manager for all global client keybinds and per-module toggle/hold
 * keybinds, including conflict detection and config serialization.
 */
public final class KeybindManager {

    // Global bind IDs.
    public static final String GLOBAL_MENU = "global.menu";
    public static final String GLOBAL_HUD_EDITOR = "global.hud_editor";
    public static final String GLOBAL_ZOOM = "global.zoom";
    public static final String GLOBAL_FREELOOK = "global.freelook";
    public static final String GLOBAL_SNAPLOOK = "global.snaplook";

    // Canonical GLFW key codes used as defaults.
    public static final int GLFW_KEY_C = 67;
    public static final int GLFW_KEY_V = 86;
    public static final int GLFW_KEY_LEFT_ALT = 342;
    public static final int GLFW_KEY_RIGHT_SHIFT = 344;

    private static final String MODULE_PREFIX = "module.";

    private final Map<String, Keybind> defaults = new LinkedHashMap<>();
    private final Map<String, Keybind> binds = new LinkedHashMap<>();

    public KeybindManager() {
        registerDefault(GLOBAL_MENU, Keybind.key(GLFW_KEY_RIGHT_SHIFT, BindMode.TOGGLE));
        registerDefault(GLOBAL_HUD_EDITOR, Keybind.unbound(BindMode.TOGGLE));
        registerDefault(GLOBAL_ZOOM, Keybind.key(GLFW_KEY_C, BindMode.HOLD));
        registerDefault(GLOBAL_FREELOOK, Keybind.key(GLFW_KEY_LEFT_ALT, BindMode.HOLD));
        registerDefault(GLOBAL_SNAPLOOK, Keybind.key(GLFW_KEY_V, BindMode.HOLD));
    }

    public static String moduleBindId(String moduleId) {
        return MODULE_PREFIX + moduleId;
    }

    /** Seeds default unbound entries for every registered module. */
    public void registerModules(ModuleRegistry registry) {
        for (ClientModule module : registry.all()) {
            registerDefault(moduleBindId(module.id()), Keybind.unbound(BindMode.TOGGLE));
        }
    }

    private void registerDefault(String id, Keybind defaultBind) {
        defaults.put(id, defaultBind);
        binds.putIfAbsent(id, defaultBind);
    }

    public Keybind get(String id) {
        return binds.getOrDefault(id, Keybind.unbound());
    }

    public Keybind defaultOf(String id) {
        return defaults.getOrDefault(id, Keybind.unbound());
    }

    public void set(String id, Keybind bind) {
        binds.put(id, bind == null ? Keybind.unbound() : bind);
    }

    public void setMode(String id, BindMode mode) {
        set(id, get(id).withMode(mode));
    }

    public void unbind(String id) {
        set(id, get(id).withMode(get(id).mode()).equals(Keybind.unbound())
                ? Keybind.unbound()
                : Keybind.unbound(get(id).mode()));
    }

    public void resetDefaults() {
        binds.clear();
        binds.putAll(defaults);
    }

    public Map<String, Keybind> all() {
        return Collections.unmodifiableMap(binds);
    }

    /** Returns every bind ID that shares its bound input with at least one other bind. */
    public Set<String> conflicts() {
        Set<String> colliding = new LinkedHashSet<>();
        List<Map.Entry<String, Keybind>> entries = new ArrayList<>(binds.entrySet());
        for (int i = 0; i < entries.size(); i++) {
            Keybind a = entries.get(i).getValue();
            if (!a.isBound()) {
                continue;
            }
            for (int j = i + 1; j < entries.size(); j++) {
                Keybind b = entries.get(j).getValue();
                if (a.sameInput(b)) {
                    colliding.add(entries.get(i).getKey());
                    colliding.add(entries.get(j).getKey());
                }
            }
        }
        return colliding;
    }

    /** Returns all other bind IDs colliding with {@code id}. */
    public List<String> conflictsFor(String id) {
        Keybind target = binds.get(id);
        if (target == null || !target.isBound()) {
            return List.of();
        }
        List<String> others = new ArrayList<>();
        for (Map.Entry<String, Keybind> entry : binds.entrySet()) {
            if (!entry.getKey().equals(id) && target.sameInput(entry.getValue())) {
                others.add(entry.getKey());
            }
        }
        return others;
    }

    public void loadFrom(Map<String, JayverConfig.KeybindState> persisted) {
        if (persisted == null) {
            return;
        }
        for (Map.Entry<String, JayverConfig.KeybindState> entry : persisted.entrySet()) {
            JayverConfig.KeybindState state = entry.getValue();
            if (state == null) {
                continue;
            }
            Keybind fallback = defaults.getOrDefault(entry.getKey(), Keybind.unbound());
            BindMode mode = state.mode == null ? fallback.mode() : BindMode.parse(state.mode);
            binds.put(entry.getKey(), Keybind.parse(state.bind, mode));
        }
    }

    public Map<String, JayverConfig.KeybindState> toConfigMap() {
        Map<String, JayverConfig.KeybindState> out = new LinkedHashMap<>();
        for (Map.Entry<String, Keybind> entry : binds.entrySet()) {
            Keybind bind = entry.getValue();
            out.put(entry.getKey(), new JayverConfig.KeybindState(bind.serialize(), bind.mode().name()));
        }
        return out;
    }

    /** Default global bind map used when migrating legacy configs to v3. */
    public static Map<String, JayverConfig.KeybindState> defaultGlobalConfigMap() {
        KeybindManager manager = new KeybindManager();
        return manager.toConfigMap();
    }
}
