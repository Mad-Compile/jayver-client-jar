package dev.jayver.client.core.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackgroundPoolAndMotionTest {

    @Test
    void randomSelectionAvoidsRepeatingLastPickWhenTwoOrMoreExist() {
        List<String> pool = List.of("client-bg3", "menu_bg");
        Random rng = new Random(42);
        for (int i = 0; i < 20; i++) {
            assertNotEquals("client-bg3", BackgroundPool.pickStatic(pool, "Random", "client-bg3", rng));
            assertNotEquals("menu_bg", BackgroundPool.pickStatic(pool, "Random", "menu_bg", rng));
        }
    }

    @Test
    void explicitModeAndCycleExcludeAnimatedAndHandleLegacyValue() {
        List<String> pool = List.of("client-bg3", "menu_bg");
        assertEquals("client-bg3", BackgroundPool.pickStatic(pool, "client-bg3", "client-bg3", new Random(0)));
        assertEquals("Scene 3", BackgroundPool.displayName("client-bg3"));
        assertEquals("Obsidian", BackgroundPool.displayName("menu_bg"));
        assertEquals(BackgroundPool.MODE_RANDOM, BackgroundPool.displayName("Animated"));
        assertEquals(List.of("Random", "client-bg3", "menu_bg"), BackgroundPool.allModes(pool));
        assertNotEquals("client-bg3", BackgroundPool.pickStatic(pool, "Animated", "client-bg3", new Random(7)));

        String next = BackgroundPool.nextMode(pool, "Random");
        assertEquals("client-bg3", next);
        next = BackgroundPool.nextMode(pool, next);
        assertEquals("menu_bg", next);
        next = BackgroundPool.nextMode(pool, next);
        assertEquals("Random", next);
    }

    @Test
    void motionStateExponentialSmoothingConvergesFrameRateIndependently() {
        MotionState m = new MotionState();
        long t0 = 1_000_000_000L;
        assertEquals(0.0f, m.hover("btn", false, t0), 1e-4f);
        float half = m.hover("btn", true, t0 + 50_000_000L); // 1 tau -> ~0.632
        assertTrue(half > 0.55f && half < 0.72f, "expected ~0.632 at 1 tau, got " + half);
        m.hover("btn", true, t0 + 250_000_000L);
        float done = m.hover("btn", true, t0 + 500_000_000L);
        assertEquals(1.0f, done, 1e-3f);
    }
}
