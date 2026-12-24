package dev.jayver.client.core.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The brief's HUD acceptance check: default pill positions must never
 * collide at any supported GUI scale — from 270px virtual heights (scale 4
 * on 1080p) through 540px+ (scale 2) — must clear the default chat strip
 * and the hotbar, and a fresh install must ship ONLY FPS + Coordinates.
 */
class HudDefaultsTest {

    /** Virtual resolutions across the supported GUI-scale range. */
    private static final int[][] SIZES = {
            {480, 270},   // 1080p @ 4×
            {640, 360},   // 1440p @ 4× / 1080p ≈ 3.6×
            {854, 480},   // 1080p @ ~2.25×
            {960, 540},   // 1080p @ 2×
            {1280, 720}   // 1440p @ 2× / 4K @ 3×
    };

    /** Right edge of the vanilla chat column (maxWidth 320 + margins). */
    private static final int CHAT_RIGHT = 322;

    private static HudLayout layout() {
        HudLayout layout = new HudLayout();
        for (HudWidget widget : HudDefaults.widgets()) {
            layout.register(widget);
        }
        return layout;
    }

    @Test
    void allWidgetsStayOnScreenAndPairwiseDisjoint() {
        for (int[] size : SIZES) {
            int w = size[0];
            int h = size[1];
            HudLayout layout = layout();
            layout.clampAll(w, h);

            List<HudWidget> widgets = new ArrayList<>(layout.all());
            for (int i = 0; i < widgets.size(); i++) {
                HudWidget widget = widgets.get(i);
                int rw = (int) Math.ceil(widget.scaledWidth());
                int rh = (int) Math.ceil(widget.scaledHeight());
                int rx = widget.pixelX(w);
                int ry = widget.pixelY(h);

                assertTrue(rx >= 0 && ry >= 0 && rx + rw <= w && ry + rh <= h,
                        widget.id() + " off-screen at " + w + "x" + h
                                + " rect=[" + rx + "," + ry + "," + rw + "," + rh + "]");

                for (int j = 0; j < i; j++) {
                    HudWidget other = widgets.get(j);
                    int ow = (int) Math.ceil(other.scaledWidth());
                    int oh = (int) Math.ceil(other.scaledHeight());
                    int ox = other.pixelX(w);
                    int oy = other.pixelY(h);
                    boolean overlap = rx < ox + ow && ox < rx + rw && ry < oy + oh && oy < ry + rh;
                    assertFalse(overlap, "collision at " + w + "x" + h + ": " + widget.id()
                            + " [" + rx + "," + ry + "," + rw + "," + rh + "] vs " + other.id()
                            + " [" + ox + "," + oy + "," + ow + "," + oh + "]");
                }
            }
        }
    }

    @Test
    void freshInstallShowsOnlyFpsAndCoordinates() {
        for (HudWidget widget : HudDefaults.widgets()) {
            boolean expectVisible = widget.id().equals("fps") || widget.id().equals("coords");
            assertEquals(expectVisible, widget.isVisible(),
                    widget.id() + " default visibility");
        }
    }

    @Test
    void fpsSitsBottomLeftBelowChat() {
        for (int[] size : SIZES) {
            int w = size[0];
            int h = size[1];
            HudLayout layout = layout();
            HudWidget fps = layout.get("fps").orElseThrow();

            // x = 8, y = screenHeight - 22 (14px pill, 8px bottom inset).
            assertEquals(8, fps.pixelX(w), "fps x at " + w);
            assertEquals(h - 22, fps.pixelY(h), "fps y at height " + h);

            // Below the chat box: chat's lowest background row ends at H-31.
            assertTrue(fps.pixelY(h) >= h - 31,
                    "fps must clear the chat strip at height " + h);
            // Left of the hotbar (hotbar spans center ± 91).
            assertTrue(fps.pixelX(w) + (int) Math.ceil(fps.scaledWidth()) <= w / 2 - 91,
                    "fps must clear the hotbar at width " + w);
        }
    }

    @Test
    void coordinatesTopLeftAt8By8() {
        for (int[] size : SIZES) {
            HudLayout layout = layout();
            HudWidget coords = layout.get("coords").orElseThrow();
            assertEquals(8, coords.pixelX(size[0]), "coords x");
            assertEquals(8, coords.pixelY(size[1]), "coords y");
        }
    }

    @Test
    void leftColumnGapsArePixelConstant() {
        for (int h : new int[]{270, 480, 540, 720}) {
            HudLayout layout = layout();
            layout.clampAll(960, h);

            HudWidget coords = layout.get("coords").orElseThrow();
            HudWidget frameTime = layout.get("frame_time").orElseThrow();
            HudWidget clock = layout.get("clock").orElseThrow();
            HudWidget effects = layout.get("effects").orElseThrow();

            int gap1 = frameTime.pixelY(h) - (coords.pixelY(h) + (int) Math.ceil(coords.scaledHeight()));
            int gap2 = clock.pixelY(h) - (frameTime.pixelY(h) + (int) Math.ceil(frameTime.scaledHeight()));
            int gap3 = effects.pixelY(h) - (clock.pixelY(h) + (int) Math.ceil(clock.scaledHeight()));
            assertTrue(gap1 >= 4, "coords→frame_time gap " + gap1 + "px at height " + h);
            assertTrue(gap2 >= 4, "frame_time→clock gap " + gap2 + "px at height " + h);
            assertTrue(gap3 >= 4, "clock→effects gap " + gap3 + "px at height " + h);
        }
    }

    @Test
    void rightSideWidgetsClearChatAndHotbar() {
        for (int[] size : SIZES) {
            int w = size[0];
            int h = size[1];
            HudLayout layout = layout();

            HudWidget keystrokes = layout.get("keystrokes").orElseThrow();
            // Right of the chat column and above the hotbar band.
            assertTrue(keystrokes.pixelX(w) >= CHAT_RIGHT,
                    "keystrokes must clear chat at width " + w);
            assertTrue(keystrokes.pixelY(h) + (int) Math.ceil(keystrokes.scaledHeight()) <= h - 22,
                    "keystrokes must clear the hotbar at height " + h);

            HudWidget cps = layout.get("cps").orElseThrow();
            assertTrue(cps.pixelX(w) >= CHAT_RIGHT, "cps must clear chat at width " + w);
            assertTrue(cps.pixelX(w) >= w / 2 + 91 || cps.pixelY(h) >= h - 22,
                    "cps must clear the hotbar at width " + w);

            HudWidget armor = layout.get("armor").orElseThrow();
            assertTrue(armor.pixelX(w) >= w / 2 + 91 || armor.pixelY(h) + 24 <= h - 22
                            || armor.pixelY(h) >= h - 22,
                    "armor must clear the hotbar at width " + w);
        }
    }

    @Test
    void resetRestoresDefaultVisibilityAndSlots() {
        HudLayout layout = layout();
        HudWidget fps = layout.get("fps").orElseThrow();
        HudWidget keystrokes = layout.get("keystrokes").orElseThrow();

        fps.setVisible(false);
        keystrokes.setVisible(true);
        keystrokes.setPixelPosition(100, 100, 960, 540);

        layout.resetToDefaults();

        assertTrue(fps.isVisible(), "fps visible after reset");
        assertFalse(keystrokes.isVisible(), "keystrokes hidden after reset");
        // BOTTOM_RIGHT: left edge = width - insetX - widgetWidth.
        assertEquals(960 - 8 - 72, keystrokes.pixelX(960), "keystrokes x restored");
        assertEquals(540 - 30 - 74, keystrokes.pixelY(540), "keystrokes y restored");
    }
}
