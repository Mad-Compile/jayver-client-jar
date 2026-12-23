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
    void curveIsMonotonicAndEasesOut() {
        Ease ease = Ease.STANDARD;
        float previous = 0f;
        for (int i = 1; i <= 40; i++) {
            float v = ease.apply(i / 40f);
            assertTrue(v >= previous - 1e-5f, "must be monotonic at t=" + i / 40f);
            previous = v;
        }
        // EaseStandard is an ease-out curve: progress leads linear time
        // early and converges to 1 at the end (never exceeds the range).
        assertTrue(ease.apply(0.1f) > 0.1f, "early progress must lead linear time");
        assertTrue(ease.apply(0.9f) > 0.9f, "late progress stays above linear until the end");
        assertTrue(ease.apply(0.9f) <= 1f, "never exceeds 1");
    }

    @Test
    void hoverEaseGlidesBetweenStates() {
        HoverEase hover = new HoverEase(Ease.STANDARD);
        long t0 = 1_000L;

        assertEquals(0f, hover.progress("btn", true, t0), 1e-6); // first sighting starts at 0
        float mid = hover.progress("btn", true, t0 + 100);       // half of the 200ms duration
        assertTrue(mid > 0f && mid < 1f, "mid-transition value in (0,1), got " + mid);
        assertEquals(1f, hover.progress("btn", true, t0 + 250), 1e-6);

        // Leaving: the first call registers the flip (value still 1), the
        // next samples 100ms into the 200ms ease-out back down.
        hover.progress("btn", false, t0 + 300);
        float back = hover.progress("btn", false, t0 + 400);
        assertTrue(back > 0f && back < 1f, "mid ease-out value in (0,1), got " + back);
        assertEquals(0f, hover.progress("btn", false, t0 + 700), 1e-6);
    }

    @Test
    void lerpColorInterpolatesChannels() {
        assertEquals(0xFF000000, Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 1f));
        int half = Ease.lerpColor(0xFF000000, 0xFFFFFFFF, 0.5f);
        assertEquals(0xFF808080, half);
    }
}
