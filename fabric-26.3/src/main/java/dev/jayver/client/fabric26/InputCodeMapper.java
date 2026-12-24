package dev.jayver.client.fabric26;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.core.keybinds.Keybind;

/**
 * Translates between MC 26.3 SDL3 scancodes / mouse button codes and the
 * canonical GLFW-compatible codes stored in {@link Keybind}.
 */
public final class InputCodeMapper {

    private InputCodeMapper() {
    }

    /** Converts an MC 26.3 SDL3 scancode to a canonical GLFW keycode. */
    public static int sdlToGlfwKey(int sdl) {
        if (sdl >= InputConstants.KEY_A && sdl <= InputConstants.KEY_Z) {
            return 'A' + (sdl - InputConstants.KEY_A);
        }
        if (sdl >= InputConstants.KEY_1 && sdl <= InputConstants.KEY_9) {
            return '1' + (sdl - InputConstants.KEY_1);
        }
        if (sdl == InputConstants.KEY_0) {
            return '0';
        }
        if (sdl >= InputConstants.KEY_F1 && sdl <= InputConstants.KEY_F12) {
            return 290 + (sdl - InputConstants.KEY_F1);
        }
        if (sdl >= InputConstants.KEY_F13 && sdl <= InputConstants.KEY_F24) {
            return 302 + (sdl - InputConstants.KEY_F13);
        }
        if (sdl >= InputConstants.KEY_NUMPAD1 && sdl <= InputConstants.KEY_NUMPAD9) {
            return 321 + (sdl - InputConstants.KEY_NUMPAD1);
        }
        if (sdl == InputConstants.KEY_NUMPAD0) {
            return 320;
        }
        return switch (sdl) {
            case InputConstants.KEY_SPACE -> 32;
            case InputConstants.KEY_APOSTROPHE -> 39;
            case InputConstants.KEY_COMMA -> 44;
            case InputConstants.KEY_MINUS -> 45;
            case InputConstants.KEY_PERIOD -> 46;
            case InputConstants.KEY_SLASH -> 47;
            case InputConstants.KEY_SEMICOLON -> 59;
            case InputConstants.KEY_EQUALS -> 61;
            case InputConstants.KEY_LBRACKET -> 91;
            case InputConstants.KEY_BACKSLASH -> 92;
            case InputConstants.KEY_RBRACKET -> 93;
            case InputConstants.KEY_GRAVE -> 96;
            case InputConstants.KEY_ESCAPE -> 256;
            case InputConstants.KEY_RETURN -> 257;
            case InputConstants.KEY_TAB -> 258;
            case InputConstants.KEY_BACKSPACE -> 259;
            case InputConstants.KEY_INSERT -> 260;
            case InputConstants.KEY_DELETE -> 261;
            case InputConstants.KEY_RIGHT -> 262;
            case InputConstants.KEY_LEFT -> 263;
            case InputConstants.KEY_DOWN -> 264;
            case InputConstants.KEY_UP -> 265;
            case InputConstants.KEY_PAGEUP -> 266;
            case InputConstants.KEY_PAGEDOWN -> 267;
            case InputConstants.KEY_HOME -> 268;
            case InputConstants.KEY_END -> 269;
            case InputConstants.KEY_CAPSLOCK -> 280;
            case InputConstants.KEY_SCROLLLOCK -> 281;
            case InputConstants.KEY_NUMLOCK -> 282;
            case InputConstants.KEY_PRINTSCREEN -> 283;
            case InputConstants.KEY_PAUSE -> 284;
            case InputConstants.KEY_NUMPADCOMMA -> 330;
            case InputConstants.KEY_NUMPADENTER -> 335;
            case InputConstants.KEY_NUMPADEQUALS -> 336;
            case InputConstants.KEY_MULTIPLY -> 332;
            case InputConstants.KEY_ADD -> 334;
            case InputConstants.KEY_LSHIFT -> 340;
            case InputConstants.KEY_LCONTROL -> 341;
            case InputConstants.KEY_LALT -> 342;
            case InputConstants.KEY_LGUI -> 343;
            case InputConstants.KEY_RSHIFT -> 344;
            case InputConstants.KEY_RCONTROL -> 345;
            case InputConstants.KEY_RALT -> 346;
            case InputConstants.KEY_RGUI -> 347;
            default -> sdl;
        };
    }

    /** Converts a canonical GLFW keycode to an MC 26.3 SDL3 scancode. */
    public static int glfwToSdlKey(int glfw) {
        if (glfw >= 'A' && glfw <= 'Z') {
            return InputConstants.KEY_A + (glfw - 'A');
        }
        if (glfw >= '1' && glfw <= '9') {
            return InputConstants.KEY_1 + (glfw - '1');
        }
        if (glfw == '0') {
            return InputConstants.KEY_0;
        }
        if (glfw >= 290 && glfw <= 301) {
            return InputConstants.KEY_F1 + (glfw - 290);
        }
        if (glfw >= 302 && glfw <= 313) {
            return InputConstants.KEY_F13 + (glfw - 302);
        }
        if (glfw >= 321 && glfw <= 329) {
            return InputConstants.KEY_NUMPAD1 + (glfw - 321);
        }
        if (glfw == 320) {
            return InputConstants.KEY_NUMPAD0;
        }
        return switch (glfw) {
            case 32 -> InputConstants.KEY_SPACE;
            case 39 -> InputConstants.KEY_APOSTROPHE;
            case 44 -> InputConstants.KEY_COMMA;
            case 45 -> InputConstants.KEY_MINUS;
            case 46 -> InputConstants.KEY_PERIOD;
            case 47 -> InputConstants.KEY_SLASH;
            case 59 -> InputConstants.KEY_SEMICOLON;
            case 61 -> InputConstants.KEY_EQUALS;
            case 91 -> InputConstants.KEY_LBRACKET;
            case 92 -> InputConstants.KEY_BACKSLASH;
            case 93 -> InputConstants.KEY_RBRACKET;
            case 96 -> InputConstants.KEY_GRAVE;
            case 256 -> InputConstants.KEY_ESCAPE;
            case 257 -> InputConstants.KEY_RETURN;
            case 258 -> InputConstants.KEY_TAB;
            case 259 -> InputConstants.KEY_BACKSPACE;
            case 260 -> InputConstants.KEY_INSERT;
            case 261 -> InputConstants.KEY_DELETE;
            case 262 -> InputConstants.KEY_RIGHT;
            case 263 -> InputConstants.KEY_LEFT;
            case 264 -> InputConstants.KEY_DOWN;
            case 265 -> InputConstants.KEY_UP;
            case 266 -> InputConstants.KEY_PAGEUP;
            case 267 -> InputConstants.KEY_PAGEDOWN;
            case 268 -> InputConstants.KEY_HOME;
            case 269 -> InputConstants.KEY_END;
            case 280 -> InputConstants.KEY_CAPSLOCK;
            case 281 -> InputConstants.KEY_SCROLLLOCK;
            case 282 -> InputConstants.KEY_NUMLOCK;
            case 283 -> InputConstants.KEY_PRINTSCREEN;
            case 284 -> InputConstants.KEY_PAUSE;
            case 330 -> InputConstants.KEY_NUMPADCOMMA;
            case 332 -> InputConstants.KEY_MULTIPLY;
            case 334 -> InputConstants.KEY_ADD;
            case 335 -> InputConstants.KEY_NUMPADENTER;
            case 336 -> InputConstants.KEY_NUMPADEQUALS;
            case 340 -> InputConstants.KEY_LSHIFT;
            case 341 -> InputConstants.KEY_LCONTROL;
            case 342 -> InputConstants.KEY_LALT;
            case 343 -> InputConstants.KEY_LGUI;
            case 344 -> InputConstants.KEY_RSHIFT;
            case 345 -> InputConstants.KEY_RCONTROL;
            case 346 -> InputConstants.KEY_RALT;
            case 347 -> InputConstants.KEY_RGUI;
            default -> glfw;
        };
    }

    /** Converts an MC 26.3 SDL3 mouse button to canonical 0-based index (0=LMB,1=RMB,2=MMB,3=M4,4=M5). */
    public static int sdlToCanonicalMouse(int sdlBtn) {
        return switch (sdlBtn) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> sdlBtn >= 4 ? sdlBtn - 1 : -1;
        };
    }

    /** Converts canonical 0-based mouse button index to MC 26.3 SDL3 mouse button. */
    public static int canonicalToSdlMouse(int btn) {
        return switch (btn) {
            case 0 -> InputConstants.MOUSE_BUTTON_LEFT;
            case 1 -> InputConstants.MOUSE_BUTTON_RIGHT;
            case 2 -> InputConstants.MOUSE_BUTTON_MIDDLE;
            default -> btn >= 3 ? btn + 1 : -1;
        };
    }

    public static InputConstants.Key toInputKey(Keybind bind) {
        if (bind == null || !bind.isBound()) {
            return InputConstants.UNKNOWN;
        }
        return bind.mouse()
                ? InputConstants.Type.MOUSE.getOrCreate(canonicalToSdlMouse(bind.code()))
                : InputConstants.Type.KEYBOARD.getOrCreate(glfwToSdlKey(bind.code()));
    }
}
