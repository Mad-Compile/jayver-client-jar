package dev.jayver.client.core.keybinds;

/**
 * Activation mode for a user-configurable keybind.
 */
public enum BindMode {
    TOGGLE,
    HOLD;

    public static BindMode parse(String value) {
        if (value == null) {
            return TOGGLE;
        }
        return "HOLD".equalsIgnoreCase(value.trim()) ? HOLD : TOGGLE;
    }
}
