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
    void fpsSitsTopLeftAt6By6() {
        for (int[] size : SIZES) {
            HudLayout layout = layout();
            HudWidget fps = layout.get("fps").orElseThrow();
            assertEquals(6, fps.pixelX(size[0]), "fps x at " + size[0]);
            assertEquals(6, fps.pixelY(size[1]), "fps y at height " + size[1]);
        }
    }

    @Test
    void coordinatesSitBelowFpsWith11PxSpacing() {
        for (int[] size : SIZES) {
            HudLayout layout = layout();
            HudWidget coords = layout.get("coords").orElseThrow();
            assertEquals(6, coords.pixelX(size[0]), "coords x");
            assertEquals(17, coords.pixelY(size[1]), "coords y (6 + 11px spacing)");
        }
    }

    @Test
    void leftColumnGapsArePixelConstant() {
        for (int h : new int[]{270, 480, 540, 720}) {
            HudLayout layout = layout();
            layout.clampAll(960, h);

            HudWidget fps = layout.get("fps").orElseThrow();
            HudWidget coords = layout.get("coords").orElseThrow();
            HudWidget frameTime = layout.get("frame_time").orElseThrow();
            HudWidget clock = layout.get("clock").orElseThrow();
            HudWidget direction = layout.get("direction").orElseThrow();
            HudWidget effects = layout.get("effects").orElseThrow();

            assertTrue(coords.pixelY(h) > fps.pixelY(h) + (int) Math.ceil(fps.scaledHeight()) - 1,
                    "coords below fps");
            assertTrue(frameTime.pixelY(h) >= coords.pixelY(h) + (int) Math.ceil(coords.scaledHeight()) + 2,
                    "frame_time below coords");
            assertTrue(clock.pixelY(h) >= frameTime.pixelY(h) + (int) Math.ceil(frameTime.scaledHeight()) + 2,
                    "clock below frame_time");
            assertTrue(direction.pixelY(h) >= clock.pixelY(h) + (int) Math.ceil(clock.scaledHeight()) + 2,
                    "direction below clock");
            assertTrue(effects.pixelY(h) >= direction.pixelY(h) + (int) Math.ceil(direction.scaledHeight()) + 2,
                    "effects below direction");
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
            assertEquals(HudAnchor.BOTTOM_RIGHT, armor.anchor(), "armor must anchor bottom-right");
            assertTrue(armor.pixelX(w) >= CHAT_RIGHT, "armor must clear chat at width " + w);
            assertTrue(armor.pixelX(w) >= w / 2 + 91 || armor.pixelY(h) + 24 <= h - 22
                            || armor.pixelY(h) >= h - 22,
                    "armor must clear the hotbar at width " + w);

            HudWidget target = layout.get("target_hud").orElseThrow();
            assertTrue(target.pixelX(w) >= CHAT_RIGHT, "target_hud must clear chat at width " + w);
        }
    }

    @Test
    void resetRestoresDefaultVisibilityAndSlots() {
        HudLayout layout = layout();
        HudWidget fps = layout.get("fps").orElseThrow();
        HudWidget keystrokes = layout.get("keystrokes").orElseThrow();
        HudWidget armor = layout.get("armor").orElseThrow();

        fps.setVisible(false);
        keystrokes.setVisible(true);
        keystrokes.setPixelPosition(100, 100, 960, 540);
        armor.setVisible(true);
        armor.setPixelPosition(100, 200, 960, 540);

        layout.resetToDefaults();

        assertTrue(fps.isVisible(), "fps visible after reset");
        assertFalse(keystrokes.isVisible(), "keystrokes hidden after reset");
        assertFalse(armor.isVisible(), "armor hidden after reset");
        // BOTTOM_RIGHT: left edge = width - insetX - widgetWidth.
        assertEquals(960 - 8 - 72, keystrokes.pixelX(960), "keystrokes x restored");
        assertEquals(540 - 56 - 74, keystrokes.pixelY(540), "keystrokes y restored");
        assertEquals(960 - 8 - 110, armor.pixelX(960), "armor x restored");
        assertEquals(540 - 8 - 24, armor.pixelY(540), "armor y restored");
    }
}
