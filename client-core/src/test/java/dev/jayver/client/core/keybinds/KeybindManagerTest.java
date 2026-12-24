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
}
