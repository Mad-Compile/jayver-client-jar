package dev.jayver.client.core.pvp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PvpTrackersTest {

    @Test
    void cpsTrackerCountsOneSecondSlidingWindow() {
        CpsTracker cps = new CpsTracker();
        long t0 = 10_000_000_000L;
        cps.recordLeft(t0);
        cps.recordLeft(t0 + 200_000_000L);
        cps.recordLeft(t0 + 500_000_000L);
        cps.recordRight(t0 + 300_000_000L);

        assertEquals(3, cps.leftCps(t0 + 600_000_000L));
        assertEquals(1, cps.rightCps(t0 + 600_000_000L));

        // After 1.1s from first click, only the two later left clicks remain.
        assertEquals(2, cps.leftCps(t0 + 1_100_000_000L));
        assertEquals(1, cps.rightCps(t0 + 1_100_000_000L));

        // After 2s, everything expired.
        assertEquals(0, cps.leftCps(t0 + 2_000_000_000L));
        assertEquals(0, cps.rightCps(t0 + 2_000_000_000L));
    }

    @Test
    void combatTrackerTracksComboReachAndDamageReset() {
        CombatTracker tracker = new CombatTracker();
        long t = 1_000L;

        tracker.onAttack(42, 2.84, t);
        assertEquals(1, tracker.combo(t));
        assertTrue(tracker.hasRecentReach(t + 100L));
        assertEquals(2.84, tracker.lastReachBlocks(), 1e-6);
        assertEquals(42, tracker.activeTargetId(t + 1000L));

        tracker.onAttack(42, 2.91, t + 600L);
        assertEquals(2, tracker.combo(t + 800L));

        // Switching target resets combo count to 1.
        tracker.onAttack(99, 2.75, t + 1000L);
        assertEquals(1, tracker.combo(t + 1100L));

        // Taking damage resets combo immediately.
        tracker.onLocalDamage(t + 1200L);
        assertEquals(0, tracker.combo(t + 1200L));

        // Reach expires after 3s, target after 5s.
        assertFalse(tracker.hasRecentReach(t + 5000L));
        assertEquals(-1, tracker.activeTargetId(t + 7000L));
    }
}
