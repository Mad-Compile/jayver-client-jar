package dev.jayver.client.fabric26.perf;

import dev.jayver.client.core.telemetry.AdaptiveStabilizer;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lock-free volatile primitive snapshot of effective performance budgets,
 * refreshed once per tick so every render mixin avoids map/setting lookups.
 *
 * <p>Also exposes live zero-allocation savings counters for HUD/debug views.</p>
 */
public final class RenderPerfState {

    public static final long CHUNK_UPLOAD_SLICE_NANOS = 1_800_000L; // 1.8 ms render-thread slice

    private final AdaptiveStabilizer stabilizer = new AdaptiveStabilizer();

    public volatile boolean smartAnimations;
    public volatile int animTickStride = 1;
    public volatile int chunkUploadBudget = 16;

    public volatile boolean cullEntities;
    public volatile boolean cullBlockEntities;
    public volatile double maxEntityDistSq = 96.0 * 96.0;
    public volatile double maxPassiveDistSq = 96.0 * 96.0;
    public volatile double maxItemStandDistSq = 40.0 * 40.0;
    public volatile double maxBlockEntityDistSq = 64.0 * 64.0;

    public volatile boolean disableEntityShadows;
    public volatile boolean shadowCullAll;
    public volatile double maxShadowDistSq = 16.0 * 16.0;

    public volatile boolean distantGlintCull;
    public volatile double maxGlintDistSq = 24.0 * 24.0;
    public volatile boolean signTextCull;
    public volatile double maxSignDistSq = 20.0 * 20.0;
    public volatile boolean distantNametagCull;
    public volatile double maxNametagDistSq = 28.0 * 28.0;
    public volatile boolean distantLayerCull;
    public volatile double maxLayerDistSq = 32.0 * 32.0;

    public volatile boolean blockBreakParticleCull;
    public volatile boolean fastSkyClouds;
    public volatile boolean fastWeather;
    public volatile double weatherCullDistSq = 16.0 * 16.0;

    public volatile int maxItemEntitiesPerFrame = 128;
    public volatile int maxXpOrbsPerFrame = 64;

    public volatile int activeParticleCap = 2500;
    public volatile double ambientParticleDistSq = 48.0 * 48.0;
    public volatile int unfocusedFpsCap = 30;
    public volatile int minimizedFpsCap = 15;
    public volatile boolean fpsStabilizerActive;

    // Live diagnostics (zero-allocation primitive counters).
    public volatile int culledEntitiesLastFrame;
    public volatile int culledBlockEntitiesLastFrame;
    public volatile int culledParticlesLastSecond;

    // Cached per-frame camera pose (updated once in CameraMixin.alignWithEntity TAIL).
    public double camX;
    public double camY;
    public double camZ;
    public float camLookX;
    public float camLookY;
    public float camLookZ;
    public volatile boolean hasCamera;

    private final AtomicInteger chunkUploadsThisFrame = new AtomicInteger(0);
    private volatile long chunkSliceStartNanos;

    // Per-frame render-thread counters (reset in beginFrame()).
    public int renderedItemEntitiesThisFrame;
    public int renderedXpOrbsThisFrame;
    private int culledEntitiesAccum;
    private int culledBlockEntitiesAccum;
    private int culledParticlesAccum;
    private long lastParticleRolloverMs;

    private int lastAppliedBiomeBlend = -1;

    public void updateCamera(net.minecraft.world.phys.Vec3 pos, org.joml.Vector3fc forward) {
        if (pos == null || forward == null) {
            hasCamera = false;
            return;
        }
        camX = pos.x;
        camY = pos.y;
        camZ = pos.z;
        camLookX = forward.x();
        camLookY = forward.y();
        camLookZ = forward.z();
        hasCamera = true;
    }

    public void clearCamera() {
        hasCamera = false;
    }

    /** Fast zero-allocation, zero-sqrt behind-camera check using the cached per-frame camera pose. */
    public boolean isBehindCamera(double x, double y, double z, double minDistSq, double dotThreshold) {
        if (!hasCamera || dotThreshold >= 0.0) {
            return false;
        }
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq <= minDistSq) {
            return false;
        }
        double dot = dx * camLookX + dy * camLookY + dz * camLookZ;
        return dot < 0.0 && (dot * dot) > (dotThreshold * dotThreshold) * distSq;
    }

    public void update(Minecraft mc, JayverClientState state) {
        var boost = state.fpsBoostModule();
        var culling = state.entityCullingModule();
        var opt = state.renderOptimizerModule();
        var stab = state.fpsStabilizerModule();

        boolean boostOn = boost.isEnabled();
        String preset = boostOn ? boost.preset() : "Balanced";

        int baseParticles;
        double baseAmbientParticleDist;
        int baseAnimStride;
        int baseChunkBudget;
        int targetBiomeBlend;
        double baseEntityDist;
        double baseBeDist;
        double baseItemDist;
        int baseMaxItems;
        int baseMaxOrbs;
        boolean presetShadowCull;
        boolean presetShadowAllOff;
        boolean presetGlintCull;
        boolean presetSignCull;
        boolean presetNametagCull;
        double baseNametagDist;
        boolean presetLayerCull;
        double baseLayerDist;
        boolean presetBreakCull;
        boolean presetFastSky;
        boolean presetFastWeather;

        switch (preset) {
            case "Ultra FPS" -> {
                baseParticles = 400;
                baseAmbientParticleDist = 20.0;
                baseAnimStride = 4;
                baseChunkBudget = 4;
                targetBiomeBlend = 0; // 1x1
                baseEntityDist = 48.0;
                baseBeDist = 36.0;
                baseItemDist = 24.0;
                baseMaxItems = 32;
                baseMaxOrbs = 16;
                presetShadowCull = true;
                presetShadowAllOff = true;
                presetGlintCull = true;
                presetSignCull = true;
                presetNametagCull = true;
                baseNametagDist = 18.0;
                presetLayerCull = true;
                baseLayerDist = 32.0;
                presetBreakCull = true;
                presetFastSky = true;
                presetFastWeather = true;
            }
            case "Competitive" -> {
                baseParticles = 1000;
                baseAmbientParticleDist = 32.0;
                baseAnimStride = 2;
                baseChunkBudget = 8;
                targetBiomeBlend = 1; // 3x3
                baseEntityDist = 72.0;
                baseBeDist = 48.0;
                baseItemDist = 32.0;
                baseMaxItems = 64;
                baseMaxOrbs = 32;
                presetShadowCull = true;
                presetShadowAllOff = false;
                presetGlintCull = true;
                presetSignCull = true;
                presetNametagCull = true;
                baseNametagDist = 28.0;
                presetLayerCull = false;
                baseLayerDist = 40.0;
                presetBreakCull = false;
                presetFastSky = false;
                presetFastWeather = false;
            }
            default -> { // Balanced
                baseParticles = 2500;
                baseAmbientParticleDist = 48.0;
                baseAnimStride = 1;
                baseChunkBudget = 16;
                targetBiomeBlend = 2; // 5x5
                baseEntityDist = 96.0;
                baseBeDist = 64.0;
                baseItemDist = 48.0;
                baseMaxItems = 128;
                baseMaxOrbs = 64;
                presetShadowCull = false;
                presetShadowAllOff = false;
                presetGlintCull = false;
                presetSignCull = false;
                presetNametagCull = false;
                baseNametagDist = 48.0;
                presetLayerCull = false;
                baseLayerDist = 56.0;
                presetBreakCull = false;
                presetFastSky = false;
                presetFastWeather = false;
            }
        }

        // Adaptive FPS Stabilizer.
        boolean stabOn = stab.isEnabled() && stab.autoTrim();
        int floor = stab.targetFloor();
        int low1Pct = (int) Math.round(state.cachedSnapshot().fps1PctLow());
        stabilizer.update(low1Pct, floor, stabOn);
        fpsStabilizerActive = stabOn && stabilizer.qualityFactor() < 0.99;

        unfocusedFpsCap = stab.isEnabled() ? stab.unfocusedFpsCap() : 30;
        minimizedFpsCap = stab.isEnabled() ? stab.minimizedFpsCap() : 15;

        // Smart animations & chunk upload budget.
        smartAnimations = boostOn && boost.smartAnimations() && PerfCompat.shouldManageAnimations();
        animTickStride = smartAnimations ? baseAnimStride : 1;
        chunkUploadBudget = boostOn && PerfCompat.shouldManageChunkBudget()
                ? Math.min(baseChunkBudget, boost.chunkUploadBudget())
                : 64;

        // Fast biome blend (never fight user when boost is OFF).
        if (boostOn && mc != null && mc.options != null && boost.fastBiomeBlend()) {
            int want = Math.min(targetBiomeBlend, boost.biomeBlendRadius());
            if (want != lastAppliedBiomeBlend) {
                lastAppliedBiomeBlend = want;
                try {
                    mc.options.biomeBlendRadius().set(want);
                } catch (Exception ignored) {
                }
            }
        } else {
            lastAppliedBiomeBlend = -1;
        }

        // Entity & block entity culling (respect explicit slider values without clamping to preset).
        boolean ecOn = culling.isEnabled() || boostOn;
        cullEntities = ecOn && (!culling.isEnabled() || culling.cullEntities()) && PerfCompat.shouldRunOcclusionCulling();
        cullBlockEntities = ecOn && (!culling.isEnabled() || culling.cullBlockEntities()) && PerfCompat.shouldRunOcclusionCulling();

        double entDist = culling.isEnabled() ? culling.entityDistance() : baseEntityDist;
        double beDist = culling.isEnabled() ? culling.blockEntityDistance() : baseBeDist;
        double itemDist = culling.isEnabled() ? culling.itemStandDistance() : baseItemDist;

        entDist = stabilizer.scaleDistance(entDist, 28.0);
        beDist = stabilizer.scaleDistance(beDist, 20.0);
        itemDist = stabilizer.scaleDistance(itemDist, 16.0);

        maxEntityDistSq = entDist * entDist;
        maxPassiveDistSq = entDist * entDist; // Bug #5 fixed: honor user entityDistance slider.
        maxBlockEntityDistSq = beDist * beDist;
        maxItemStandDistSq = itemDist * itemDist;

        maxItemEntitiesPerFrame = baseMaxItems;
        maxXpOrbsPerFrame = baseMaxOrbs;

        // Render optimizer toggles (preset OR explicit module toggle).
        boolean optOn = opt.isEnabled();
        boolean legacyShadowOff = state.config().client.disableEntityShadows;
        shadowCullAll = legacyShadowOff || (boostOn && presetShadowAllOff);
        disableEntityShadows = shadowCullAll
                || (boostOn && presetShadowCull)
                || (optOn && opt.disableEntityShadows());
        maxShadowDistSq = 16.0 * 16.0;

        distantGlintCull = (boostOn && presetGlintCull) || (optOn && opt.distantGlintCull());
        double gDist = optOn ? opt.glintDistance() : 24.0;
        maxGlintDistSq = gDist * gDist;

        signTextCull = (boostOn && presetSignCull) || (optOn && opt.signTextCull());
        double sDist = optOn ? opt.signDistance() : 20.0;
        maxSignDistSq = sDist * sDist;

        distantNametagCull = (boostOn && presetNametagCull) || (optOn && opt.distantNametagCull());
        double nDist = optOn ? Math.min(baseNametagDist, opt.nametagDistance()) : baseNametagDist;
        nDist = stabilizer.scaleDistance(nDist, 12.0);
        maxNametagDistSq = nDist * nDist;

        distantLayerCull = (boostOn && presetLayerCull) || (optOn && opt.distantLayerCull())
                || (fpsStabilizerActive && stabilizer.qualityFactor() < 0.72);
        double lDist = optOn ? Math.min(baseLayerDist, opt.layerDistance()) : baseLayerDist;
        lDist = stabilizer.scaleDistance(lDist, 20.0);
        maxLayerDistSq = lDist * lDist;

        blockBreakParticleCull = (boostOn && presetBreakCull) || (optOn && opt.blockBreakParticleCull());
        fastSkyClouds = (boostOn && presetFastSky) || (optOn && opt.fastSkyClouds());
        fastWeather = (boostOn && presetFastWeather) || fastSkyClouds;
        weatherCullDistSq = 16.0 * 16.0;

        activeParticleCap = stabilizer.scaleParticleCap(baseParticles);
        double apDist = stabilizer.scaleDistance(baseAmbientParticleDist, 16.0);
        ambientParticleDistSq = apDist * apDist;

        // Roll per-second particle cull diagnostic counter.
        long nowMs = System.currentTimeMillis();
        if (lastParticleRolloverMs == 0L) {
            lastParticleRolloverMs = nowMs;
        } else if (nowMs - lastParticleRolloverMs >= 1000L) {
            culledParticlesLastSecond = culledParticlesAccum;
            culledParticlesAccum = 0;
            lastParticleRolloverMs = nowMs;
        }

        OcclusionCuller.instance().submitFrame(mc, cullEntities, cullBlockEntities, maxEntityDistSq);
    }

    public void beginFrame() {
        culledEntitiesLastFrame = culledEntitiesAccum;
        culledBlockEntitiesLastFrame = culledBlockEntitiesAccum;
        culledEntitiesAccum = 0;
        culledBlockEntitiesAccum = 0;
        renderedItemEntitiesThisFrame = 0;
        renderedXpOrbsThisFrame = 0;
        chunkUploadsThisFrame.set(0);
        chunkSliceStartNanos = System.nanoTime();
        JayverPulse.nextBlockEntityFrame();
    }

    /** Starts a fresh 1.8ms render-thread chunk upload slice without resetting frame counters. */
    public void beginChunkUploadSlice() {
        chunkUploadsThisFrame.set(0);
        chunkSliceStartNanos = System.nanoTime();
    }

    /** Render-thread count + 1.8ms time-slice guard for chunk buffer uploads. */
    public boolean allowChunkUpload() {
        if (!PerfCompat.shouldManageChunkBudget() || chunkUploadBudget >= 64) {
            return true;
        }
        if (chunkUploadsThisFrame.get() >= chunkUploadBudget) {
            return false;
        }
        long elapsed = System.nanoTime() - chunkSliceStartNanos;
        if (chunkSliceStartNanos != 0L && elapsed >= CHUNK_UPLOAD_SLICE_NANOS && chunkUploadsThisFrame.get() > 0) {
            return false;
        }
        chunkUploadsThisFrame.incrementAndGet();
        return true;
    }

    public void markEntityCulled() {
        culledEntitiesAccum++;
    }

    public void markBlockEntityCulled() {
        culledBlockEntitiesAccum++;
    }

    public void markParticleCulled() {
        culledParticlesAccum++;
    }

    public double stabilizerQuality() {
        return stabilizer.qualityFactor();
    }

    public void reset() {
        stabilizer.reset();
        hasCamera = false;
        lastAppliedBiomeBlend = -1;
        culledEntitiesLastFrame = 0;
        culledBlockEntitiesLastFrame = 0;
        culledParticlesLastSecond = 0;
        culledEntitiesAccum = 0;
        culledBlockEntitiesAccum = 0;
        culledParticlesAccum = 0;
        renderedItemEntitiesThisFrame = 0;
        renderedXpOrbsThisFrame = 0;
        chunkUploadsThisFrame.set(0);
        OcclusionCuller.instance().reset();
    }
}
