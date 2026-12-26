package dev.jayver.client.core.keybinds;

import java.util.Locale;

/**
 * Platform-neutral keybind storing either a GLFW keyboard keycode or a
 * canonical 0-based mouse button index ({@code 0 = LMB}, {@code 1 = RMB},
 * {@code 2 = MMB}, {@code 3 = M4}, {@code 4 = M5}, ...).
 *
 * <p>Serialization format: {@code "none"}, {@code "key:<glfw>"}, or
 * {@code "mouse:<btn>"}.</p>
 */
public record Keybind(int code, boolean mouse, BindMode mode) {

    public static final int UNBOUND = -1;

    public Keybind {
        if (code < 0) {
            code = UNBOUND;
            mouse = false;
        }
        mode = mode == null ? BindMode.TOGGLE : mode;
    }

    public static Keybind unbound() {
        return new Keybind(UNBOUND, false, BindMode.TOGGLE);
    }

    public static Keybind unbound(BindMode mode) {
        return new Keybind(UNBOUND, false, mode);
    }

    public static Keybind key(int glfwCode) {
        return new Keybind(glfwCode, false, BindMode.TOGGLE);
    }

    public static Keybind key(int glfwCode, BindMode mode) {
        return new Keybind(glfwCode, false, mode);
    }

    public static Keybind mouse(int button) {
        return new Keybind(button, true, BindMode.TOGGLE);
    }

    public static Keybind mouse(int button, BindMode mode) {
        return new Keybind(button, true, mode);
    }

    public boolean isBound() {
        return code != UNBOUND;
    }

    public Keybind withMode(BindMode nextMode) {
        return new Keybind(code, mouse, nextMode);
    }

    /** True when both binds are active and share the exact same key/mouse input. */
    public boolean sameInput(Keybind other) {
        return other != null && isBound() && other.isBound()
                && mouse == other.mouse && code == other.code;
    }

    public String serialize() {
        if (!isBound()) {
            return "none";
        }
        return (mouse ? "mouse:" : "key:") + code;
    }

    public static Keybind parse(String spec, BindMode mode) {
        BindMode resolvedMode = mode == null ? BindMode.TOGGLE : mode;
        if (spec == null) {
            return unbound(resolvedMode);
        }
        String s = spec.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || s.equals("none") || s.equals("unbound") || s.equals("-1")) {
            return unbound(resolvedMode);
        }
        try {
            if (s.startsWith("mouse:")) {
                int btn = Integer.parseInt(s.substring("mouse:".length()));
                return btn >= 0 ? new Keybind(btn, true, resolvedMode) : unbound(resolvedMode);
            }
            if (s.startsWith("key:")) {
                int key = Integer.parseInt(s.substring("key:".length()));
                return key >= 0 ? new Keybind(key, false, resolvedMode) : unbound(resolvedMode);
            }
            int key = Integer.parseInt(s);
            return key >= 0 ? new Keybind(key, false, resolvedMode) : unbound(resolvedMode);
        } catch (NumberFormatException ex) {
            return unbound(resolvedMode);
        }
    }

    /** Human-readable short label suitable for buttons and the rail footer. */
    public String displayName() {
        if (!isBound()) {
            return "None";
        }
        if (mouse) {
            return switch (code) {
                case 0 -> "Mouse 1";
                case 1 -> "Mouse 2";
                case 2 -> "Mouse 3";
                default -> "Mouse " + (code + 1);
            };
        }
        if (code >= 'A' && code <= 'Z') {
            return Character.toString((char) code);
        }
        if (code >= '0' && code <= '9') {
            return Character.toString((char) code);
        }
        if (code >= 290 && code <= 314) {
            return "F" + (code - 289);
        }
        if (code >= 320 && code <= 329) {
            return "KP " + (code - 320);
        }
        return switch (code) {
            case 32 -> "Space";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 256 -> "Esc";
            case 257 -> "Enter";
            case 258 -> "Tab";
            case 259 -> "Backspace";
            case 260 -> "Insert";
            case 261 -> "Delete";
            case 262 -> "Right";
            case 263 -> "Left";
            case 264 -> "Down";
            case 265 -> "Up";
            case 266 -> "PgUp";
            case 267 -> "PgDn";
            case 268 -> "Home";
            case 269 -> "End";
            case 280 -> "Caps";
            case 281 -> "Scroll";
            case 282 -> "NumLock";
            case 283 -> "PrtSc";
            case 284 -> "Pause";
            case 330 -> "KP .";
            case 331 -> "KP /";
            case 332 -> "KP *";
            case 333 -> "KP -";
            case 334 -> "KP +";
            case 335 -> "KP Enter";
            case 336 -> "KP =";
            case 340 -> "L-Shift";
            case 341 -> "L-Ctrl";
            case 342 -> "L-Alt";
            case 343 -> "L-Super";
            case 344 -> "R-Shift";
            case 345 -> "R-Ctrl";
            case 346 -> "R-Alt";
            case 347 -> "R-Super";
            case 348 -> "Menu";
            default -> "Key " + code;
        };
    }
}
