package dev.jayver.client.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EaseTest {

    @Test
    void endpointsAreExact() {
        Ease ease = Ease.STANDARD;
        assertEquals(0f, ease.apply(0f), 1e-6);
        assertEquals(1f, ease.apply(1f), 1e-6);
        assertEquals(0f, ease.apply(-3f), 1e-6);
        assertEquals(1f, ease.apply(9f), 1e-6);
    }

    @Test
    void curveIsMonotonicAndStartsSlow() {
        Ease ease = Ease.STANDARD;
        float previous = 0f;
        for (int i = 1; i <= 40; i++) {
            float v = ease.apply(i / 40f);
            assertTrue(v >= previous - 1e-5f, "must be monotonic at t=" + i / 40f);
            previous = v;
        }
        // EaseStandard is slow out of the gate (deceleration curve).
        assertTrue(ease.apply(0.1f) < 0.1f, "early progress must lag linear time");
        assertTrue(ease.apply(0.9f) > 0.9f, "late progress must lead linear time");
    }

    @Test
    void hoverEaseGlidesBetweenStates() {
        HoverEase hover = new HoverEase(Ease.STANDARD);
        long t0 = 1_000L;

        assertEquals(0f, hover.progress("btn", true, t0), 1e-6); // first sighting starts at 0
        float mid = hover.progress("btn", true, t0 + 100);       // half of the 200ms duration
        assertTrue(mid > 0f && mid < 1f, "mid-transition value in (0,1), got " + mid);
        assertEquals(1f, hover.progress("btn", true, t0 + 250), 1e-6);

        // Leaving: glides back down.
        float back = hover.progress("btn", false, t0 + 300);
        assertTrue(back < 1f, "must start easing out");
        assertEquals(0f, hover.progress("btn", false, t0 + 600), 1e-6);
    }

    @Test
    void lerpColorInterpolatesChannels() {
        assertEquals(0x00000000, Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 1f));
        int half = Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 0.5f);
        assertEquals(0xFF808080, half);
    }
}
