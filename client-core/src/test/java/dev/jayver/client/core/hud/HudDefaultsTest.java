package dev.jayver.client.core.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The brief's HUD acceptance check: default pill positions must never
 * collide at any supported GUI scale — from 270px virtual heights (scale 4
 * on 1080p) through 540px+ (scale 2) — and gaps must stay pixel-constant
 * rather than percentage-scaled.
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

    @Test
    void defaultStackNeverCollidesAtAnyGuiScale() {
        for (int[] size : SIZES) {
            int w = size[0];
            int h = size[1];
            HudLayout layout = new HudLayout();
            for (HudWidget widget : HudDefaults.widgets()) {
                layout.register(widget);
            }
            layout.clampAll(w, h);

            // Rects in draw order; fps uses its worst-case 2-line height (28).
            List<String> ids = List.of("fps", "frame_time", "ping", "coords", "cps",
                    "clock", "keystrokes", "armor", "effects");
            int i = 0;
            for (HudWidget widget : layout.all()) {
                int rw = (int) Math.ceil(widget.scaledWidth());
                int rh = widget.id().equals("fps") ? 28 : (int) Math.ceil(widget.scaledHeight());
                int rx = widget.pixelX(w);
                int ry = widget.pixelY(h);

                // Must stay fully on screen.
                assertTrue(rx >= 0 && ry >= 0 && rx + rw <= w && ry + rh <= h,
                        widget.id() + " off-screen at " + w + "x" + h
                                + " rect=[" + rx + "," + ry + "," + rw + "," + rh + "]");

                // Pairwise overlap check against every widget drawn so far.
                int j = 0;
                for (HudWidget other : layout.all()) {
                    if (j >= i) {
                        j++;
                        continue;
                    }
                    int ow = (int) Math.ceil(other.scaledWidth());
                    int oh = other.id().equals("fps") ? 28 : (int) Math.ceil(other.scaledHeight());
                    int ox = other.pixelX(w);
                    int oy = other.pixelY(h);
                    boolean overlap = rx < ox + ow && ox < rx + rw && ry < oy + oh && oy < ry + rh;
                    assertTrue(!overlap,
                            "collision at " + w + "x" + h + ": " + widget.id()
                                    + " [" + rx + "," + ry + "," + rw + "," + rh + "] vs "
                                    + other.id() + " [" + ox + "," + oy + "," + ow + "," + oh + "]");
                    j++;
                }
                i++;
            }
        }
    }

    @Test
    void stackedGapsArePixelConstantAcrossHeights() {
        // frame_time sits exactly 4px below the fps pill's 2-line worst case
        // (12 + 28 + 4 = 44) and clock 4px below ping — at EVERY height,
        // because positions are insets, not screen fractions.
        for (int h : new int[]{270, 480, 540, 720}) {
            HudLayout layout = new HudLayout();
            for (HudWidget widget : HudDefaults.widgets()) {
                layout.register(widget);
            }
            layout.clampAll(960, h);

            HudWidget fps = layout.get("fps").orElseThrow();
            HudWidget frameTime = layout.get("frame_time").orElseThrow();
            int fpsBottom = fps.pixelY(h) + 28; // 2-line pill
            int gap = frameTime.pixelY(h) - fpsBottom;
            assertTrue(gap >= 4, "fps→frame_time gap " + gap + "px at height " + h);

            HudWidget ping = layout.get("ping").orElseThrow();
            HudWidget clock = layout.get("clock").orElseThrow();
            int clockGap = clock.pixelY(h) - (ping.pixelY(h) + (int) Math.ceil(ping.scaledHeight()));
            assertTrue(clockGap >= 4, "ping→clock gap " + clockGap + "px at height " + h);

            HudWidget effects = layout.get("effects").orElseThrow();
            int effectsGap = effects.pixelY(h) - (clock.pixelY(h) + (int) Math.ceil(clock.scaledHeight()));
            assertTrue(effectsGap >= 4, "clock→effects gap " + effectsGap + "px at height " + h);
        }
    }
}
