package dev.jayver.client.core.hud;

import java.util.List;

/**
 * The canonical Jayver HUD stack: explicit pixel insets (not screen
 * percentages) so neighbouring pills keep constant gaps at every GUI scale.
 *
 * <p>Fresh-install defaults (2026 polish pass): <b>only FPS and Coordinates
 * are visible</b> — every other widget starts hidden and can be re-enabled
 * from the Jayver Menu / HUD Editor. Slots are audited so that even with all
 * nine widgets enabled at once no two overlap each other, the default chat
 * strip ({@code x < 322, y in [H-40, H-31]}), or the hotbar:</p>
 *
 * <ul>
 *   <li>{@code coords} top-left (8, 8) — single sleek row</li>
 *   <li>{@code frame_time} / {@code clock} / {@code effects} continue the
 *       top-left column at y = 26 / 44 / 62 (4px gaps)</li>
 *   <li>{@code ping} (y 12) and {@code armor} (y 30) in the top-right
 *       column</li>
 *   <li>{@code fps} bottom-left: insetY 8 with the 14px pill lands at
 *       {@code y = H - 22} — cleanly below the chat box</li>
 *   <li>{@code keystrokes} bottom-right above {@code cps}; both clear the
 *       hotbar at every tested width</li>
 * </ul>
 */
public final class HudDefaults {

    /** Side inset for every column (px). */
    public static final int EDGE_PX = 8;
    /** Gap between stacked pills (px). */
    public static final int GAP_PX = 4;

    private HudDefaults() {
    }

    /** Fresh default widgets in canonical render order. */
    public static List<HudWidget> widgets() {
        return List.of(
                // Top-left column.
                new HudWidget("coords", "Coordinates", HudAnchor.TOP_LEFT, EDGE_PX, 8, 200, 14, true),
                new HudWidget("frame_time", "Frame Time", HudAnchor.TOP_LEFT, EDGE_PX, 26, 80, 14, false),
                new HudWidget("clock", "Clock", HudAnchor.TOP_LEFT, EDGE_PX, 44, 80, 14, false),
                new HudWidget("effects", "Status Effects", HudAnchor.TOP_LEFT, EDGE_PX, 62, 150, 36, false),
                // Top-right column.
                new HudWidget("ping", "Ping", HudAnchor.TOP_RIGHT, EDGE_PX, 12, 80, 14, false),
                new HudWidget("armor", "Armor & Tools", HudAnchor.TOP_RIGHT, EDGE_PX, 30, 150, 24, false),
                // Bottom-left: FPS below chat (y = H - 22 at 14px tall).
                new HudWidget("fps", "FPS", HudAnchor.BOTTOM_LEFT, EDGE_PX, EDGE_PX, 110, 14, true),
                // Bottom-right: keystrokes stacked above CPS.
                new HudWidget("keystrokes", "Keystrokes", HudAnchor.BOTTOM_RIGHT, EDGE_PX, 30, 72, 74, false),
                new HudWidget("cps", "CPS", HudAnchor.BOTTOM_RIGHT, EDGE_PX, 6, 80, 14, false));
    }
}
