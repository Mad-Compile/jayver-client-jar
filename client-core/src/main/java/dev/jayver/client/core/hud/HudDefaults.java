package dev.jayver.client.core.hud;

import java.util.List;

/**
 * The canonical Jayver HUD stack: explicit pixel insets (not screen
 * percentages) so neighbouring pills keep constant 4px gaps at every GUI
 * scale — no collisions at 270px virtual heights and no drifting apart at
 * 540px+.
 *
 * <p>Stack geometry (virtual px, scale 1× widgets):</p>
 * <ul>
 *   <li>left column {@code fps y=12} (2-line worst case h=28) →
 *       {@code frame_time y=44} — 4px gap</li>
 *   <li>right column {@code ping y=12} → {@code clock y=34} →
 *       {@code effects y=56} — 4px gaps</li>
 *   <li>{@code keystrokes} bottom edge 62px above the screen bottom: clears
 *       {@code coords} (28px tall, flush) by 34px and the vanilla chat column
 *       (≈54px tall) by 8px</li>
 *   <li>{@code armor} bottom edge 22px up — 4px above the flush {@code cps}
 *       pill</li>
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
                new HudWidget("fps", "FPS", HudAnchor.TOP_LEFT, EDGE_PX, 12, 118, 18),
                new HudWidget("frame_time", "Frame Time", HudAnchor.TOP_LEFT, EDGE_PX, 44, 118, 18),
                new HudWidget("ping", "Ping", HudAnchor.TOP_RIGHT, EDGE_PX, 12, 74, 18),
                new HudWidget("coords", "Coordinates", HudAnchor.BOTTOM_LEFT, EDGE_PX, 0, 196, 28),
                new HudWidget("cps", "CPS", HudAnchor.BOTTOM_RIGHT, EDGE_PX, 0, 96, 18),
                new HudWidget("clock", "Clock", HudAnchor.TOP_RIGHT, EDGE_PX, 34, 74, 18),
                new HudWidget("keystrokes", "Keystrokes", HudAnchor.BOTTOM_LEFT, EDGE_PX, 62, 72, 74),
                new HudWidget("armor", "Armor & Tools", HudAnchor.BOTTOM_RIGHT, EDGE_PX, 22, 150, 24),
                new HudWidget("effects", "Status Effects", HudAnchor.TOP_RIGHT, EDGE_PX, 56, 150, 34));
    }
}
