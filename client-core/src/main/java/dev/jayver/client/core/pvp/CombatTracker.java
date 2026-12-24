package dev.jayver.client.core.pvp;

/**
 * Purely observational PvP trackers for Combo Counter, Reach Display and
 * Target HUD — derived strictly from local client events and synced entity
 * state (100% FairPlay-safe, zero allocations).
 */
public final class CombatTracker {

    private static final long COMBO_TIMEOUT_MS = 3_000L;
    private static final long REACH_DISPLAY_MS = 3_000L;
    private static final long TARGET_DISPLAY_MS = 5_000L;

    private int comboCount;
    private int comboTargetId = -1;
    private long lastHitMs;

    private double lastReachBlocks = -1.0;
    private long lastReachMs;

    private int activeTargetId = -1;
    private long activeTargetMs;

    /** Called when the local player lands a hit on an entity. */
    public void onAttack(int entityId, double reachBlocks, long nowMs) {
        if (comboTargetId != entityId || nowMs - lastHitMs > COMBO_TIMEOUT_MS) {
            comboCount = 1;
            comboTargetId = entityId;
        } else {
            comboCount++;
        }
        lastHitMs = nowMs;

        if (reachBlocks >= 0.0 && Double.isFinite(reachBlocks)) {
            lastReachBlocks = reachBlocks;
            lastReachMs = nowMs;
        }

        activeTargetId = entityId;
        activeTargetMs = nowMs;
    }

    /** Called when the local player takes damage (resets combo counter). */
    public void onLocalDamage(long nowMs) {
        comboCount = 0;
        comboTargetId = -1;
        lastHitMs = 0L;
    }

    public int combo(long nowMs) {
        if (comboCount > 0 && nowMs - lastHitMs > COMBO_TIMEOUT_MS) {
            comboCount = 0;
            comboTargetId = -1;
        }
        return comboCount;
    }

    public boolean hasRecentReach(long nowMs) {
        return lastReachBlocks >= 0.0 && nowMs - lastReachMs <= REACH_DISPLAY_MS;
    }

    public double lastReachBlocks() {
        return lastReachBlocks;
    }

    public int activeTargetId(long nowMs) {
        if (activeTargetId != -1 && nowMs - activeTargetMs > TARGET_DISPLAY_MS) {
            activeTargetId = -1;
        }
        return activeTargetId;
    }

    public void clear() {
        comboCount = 0;
        comboTargetId = -1;
        lastHitMs = 0L;
        lastReachBlocks = -1.0;
        lastReachMs = 0L;
        activeTargetId = -1;
        activeTargetMs = 0L;
    }
}
