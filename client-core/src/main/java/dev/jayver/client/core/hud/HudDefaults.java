package dev.jayver.client.core.hud;

import java.util.List;

/**
 * The canonical Jayver HUD stack: explicit pixel insets (not screen
 * percentages) so neighbouring pills keep constant gaps at every GUI scale.
 *
 * <p>Fresh/migrated v2 defaults: <b>only FPS and Coordinates are visible</b>,
 * stacked cleanly top-left at {@code (6, 6)} with {@code 11px} spacing. Every
 * other widget (Frame Time, Clock, Direction, Status Effects, Ping, Armor,
 * Keystrokes, CPS) starts hidden and can be toggled in the Jayver Menu / HUD
 * Editor. All slots are pairwise-disjoint and clear of the chat strip and
 * hotbar across every supported GUI scale.</p>
 */
public final class HudDefaults {

    /** Side inset for top-left/top-right native HUD widgets (px). */
    public static final int EDGE_PX = 6;
    /** Vertical line spacing between stacked top-left native rows (px). */
    public static final int ROW_STEP_PX = 11;

    private HudDefaults() {
    }

    /** Fresh default widgets in canonical render order. */
    public static List<HudWidget> widgets() {
        return List.of(
                // Top-left column: ONLY FPS + Coordinates visible by default.
                new HudWidget("fps", "FPS", HudAnchor.TOP_LEFT, EDGE_PX, 6, 64, 10, true),
                new HudWidget("coords", "Coordinates", HudAnchor.TOP_LEFT, EDGE_PX, 6 + ROW_STEP_PX, 140, 10, true),
                new HudWidget("frame_time", "Frame Time", HudAnchor.TOP_LEFT, EDGE_PX, 30, 72, 10, false),
                new HudWidget("clock", "Clock", HudAnchor.TOP_LEFT, EDGE_PX, 42, 64, 10, false),
                new HudWidget("direction", "Direction", HudAnchor.TOP_LEFT, EDGE_PX, 54, 72, 10, false),
                new HudWidget("effects", "Status Effects", HudAnchor.TOP_LEFT, EDGE_PX, 66, 140, 36, false),
                new HudWidget("combo", "Combo Counter", HudAnchor.TOP_LEFT, EDGE_PX, 104, 68, 10, false),
                new HudWidget("reach", "Reach Display", HudAnchor.TOP_LEFT, EDGE_PX, 116, 78, 10, false),
                new HudWidget("cooldowns", "Cooldowns", HudAnchor.TOP_LEFT, EDGE_PX, 128, 96, 28, false),
                new HudWidget("pvp_items", "PvP Items", HudAnchor.TOP_LEFT, EDGE_PX, 158, 102, 18, false),
                // Top-right column (kept compact and clear of the scoreboard sidebar).
                new HudWidget("ping", "Ping", HudAnchor.TOP_RIGHT, EDGE_PX, 6, 72, 10, false),
                new HudWidget("target_hud", "Target HUD", HudAnchor.TOP_RIGHT, EDGE_PX, 22, 128, 36, false),
                // Bottom-right: Armor beside the hotbar, clear of the right-side scoreboard,
                // with CPS and Keystrokes stacked cleanly above it.
                new HudWidget("keystrokes", "Keystrokes", HudAnchor.BOTTOM_RIGHT, 8, 56, 72, 74, false),
                new HudWidget("cps", "CPS", HudAnchor.BOTTOM_RIGHT, 8, 36, 72, 14, false),
                new HudWidget("armor", "Armor & Tools", HudAnchor.BOTTOM_RIGHT, 8, 8, 110, 24, false));
    }
}
