package dev.jayver.client.core.keybinds;

import dev.jayver.client.core.config.JayverConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeybindManagerTest {

    @Test
    void parsesAndSerializesKeysAndMouseButtons() {
        Keybind rshift = Keybind.parse("key:344", BindMode.TOGGLE);
        assertTrue(rshift.isBound());
        assertFalse(rshift.mouse());
        assertEquals("R-Shift", rshift.displayName());
        assertEquals("key:344", rshift.serialize());

        Keybind m4 = Keybind.parse("mouse:3", BindMode.HOLD);
        assertTrue(m4.isBound());
        assertTrue(m4.mouse());
        assertEquals("Mouse 4", m4.displayName());
        assertEquals("mouse:3", m4.serialize());
        assertEquals(BindMode.HOLD, m4.mode());

        Keybind none = Keybind.parse("none", BindMode.TOGGLE);
        assertFalse(none.isBound());
        assertEquals("None", none.displayName());
        assertEquals("none", none.serialize());
    }

    @Test
    void detectsConflictsAcrossKeyboardAndMouseBinds() {
        KeybindManager km = new KeybindManager();
        assertTrue(km.conflicts().isEmpty(), "default global binds must not conflict");

        km.set("module.fullbright", Keybind.key(KeybindManager.GLFW_KEY_C, BindMode.TOGGLE));
        Set<String> conflicts = km.conflicts();
        assertTrue(conflicts.contains(KeybindManager.GLOBAL_ZOOM));
        assertTrue(conflicts.contains("module.fullbright"));
        assertEquals(1, km.conflictsFor(KeybindManager.GLOBAL_ZOOM).size());

        km.unbind("module.fullbright");
        assertTrue(km.conflicts().isEmpty());
    }

    @Test
    void roundTripsThroughConfigMap() {
        KeybindManager src = new KeybindManager();
        src.set(KeybindManager.GLOBAL_FREELOOK, Keybind.mouse(4, BindMode.TOGGLE));
        src.set("module.hit_color", Keybind.key(72 /* H */, BindMode.HOLD));
        Map<String, JayverConfig.KeybindState> saved = src.toConfigMap();

        KeybindManager loaded = new KeybindManager();
        loaded.loadFrom(saved);
        assertEquals(Keybind.mouse(4, BindMode.TOGGLE), loaded.get(KeybindManager.GLOBAL_FREELOOK));
        assertEquals(Keybind.key(72, BindMode.HOLD), loaded.get("module.hit_color"));
    }

    @Test
    void syncsGlobalAndModuleBindIdsBidirectionallyAndPersists() {
        KeybindManager km = new KeybindManager();
        assertEquals(KeybindManager.GLOBAL_ZOOM, KeybindManager.moduleBindId("smooth_zoom"));
        assertEquals(KeybindManager.GLOBAL_FREELOOK, KeybindManager.moduleBindId("freelook"));
        assertEquals(KeybindManager.GLOBAL_SNAPLOOK, KeybindManager.moduleBindId("snaplook"));
        assertTrue(KeybindManager.isGlobalBackedModule("smooth_zoom"));
        assertTrue(KeybindManager.isGlobalBackedModule("freelook"));
        assertTrue(KeybindManager.isGlobalBackedModule("snaplook"));
        assertFalse(KeybindManager.isGlobalBackedModule("hit_color"));

        // Edit via Keybinds tab global ID -> visible via module drawer ID and legacy alias.
        km.set(KeybindManager.GLOBAL_FREELOOK, Keybind.mouse(3, BindMode.TOGGLE));
        assertEquals(Keybind.mouse(3, BindMode.TOGGLE), km.get(KeybindManager.moduleBindId("freelook")));
        assertEquals(Keybind.mouse(3, BindMode.TOGGLE), km.get("module.freelook"));
        assertTrue(km.conflicts().isEmpty());

        // Edit via legacy module alias -> updates canonical global ID and mode.
        km.set("module.smooth_zoom", Keybind.key(90 /* Z */, BindMode.TOGGLE));
        assertEquals(Keybind.key(90, BindMode.TOGGLE), km.get(KeybindManager.GLOBAL_ZOOM));
        km.setMode("module.snaplook", BindMode.TOGGLE);
        assertEquals(BindMode.TOGGLE, km.get(KeybindManager.GLOBAL_SNAPLOOK).mode());

        // Persist & reload cleanly without alias duplication or spurious conflicts.
        Map<String, JayverConfig.KeybindState> saved = km.toConfigMap();
        assertFalse(saved.containsKey("module.freelook"));
        assertFalse(saved.containsKey("module.smooth_zoom"));
        assertFalse(saved.containsKey("module.snaplook"));

        // Legacy config containing an unbound module.freelook must NOT clobber bound global.freelook.
        saved.put("module.freelook", new JayverConfig.KeybindState("none", "TOGGLE"));
        KeybindManager reloaded = new KeybindManager();
        reloaded.loadFrom(saved);
        assertEquals(Keybind.mouse(3, BindMode.TOGGLE), reloaded.get(KeybindManager.GLOBAL_FREELOOK));
        assertEquals(Keybind.mouse(3, BindMode.TOGGLE), reloaded.get(KeybindManager.moduleBindId("freelook")));
        assertEquals(Keybind.key(90, BindMode.TOGGLE), reloaded.get(KeybindManager.GLOBAL_ZOOM));
        assertEquals(BindMode.TOGGLE, reloaded.get(KeybindManager.GLOBAL_SNAPLOOK).mode());
        assertTrue(reloaded.conflicts().isEmpty());
    }

    @Test
    void macroAndWaypointGlobalBindsDefaultUnboundAndPersist() {
        KeybindManager km = new KeybindManager();
        assertFalse(km.get(KeybindManager.GLOBAL_MACRO_1).isBound());
        assertFalse(km.get(KeybindManager.GLOBAL_MACRO_2).isBound());
        assertFalse(km.get(KeybindManager.GLOBAL_MACRO_3).isBound());
        assertFalse(km.get(KeybindManager.GLOBAL_MACRO_4).isBound());
        assertFalse(km.get(KeybindManager.GLOBAL_WAYPOINT_ADD).isBound());
        assertTrue(km.conflicts().isEmpty());

        km.set(KeybindManager.GLOBAL_MACRO_1, Keybind.key(71 /* G */, BindMode.TOGGLE));
        km.set(KeybindManager.GLOBAL_WAYPOINT_ADD, Keybind.key(66 /* B */, BindMode.TOGGLE));
        Map<String, JayverConfig.KeybindState> saved = km.toConfigMap();

        KeybindManager reloaded = new KeybindManager();
        reloaded.loadFrom(saved);
        assertEquals(Keybind.key(71, BindMode.TOGGLE), reloaded.get(KeybindManager.GLOBAL_MACRO_1));
        assertEquals(Keybind.key(66, BindMode.TOGGLE), reloaded.get(KeybindManager.GLOBAL_WAYPOINT_ADD));
    }
}
