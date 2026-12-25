package dev.jayver.client.fabric26.perf;

import dev.jayver.client.core.telemetry.AdaptiveStabilizer;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;

/**
 * Lock-free volatile primitive snapshot of effective performance budgets,
 * refreshed once per tick so every render mixin avoids map/setting lookups.
 */
public final class RenderPerfState {

    private final AdaptiveStabilizer stabilizer = new AdaptiveStabilizer();

    public volatile boolean smartAnimations;
    public volatile int animTickStride = 1;
    public volatile int chunkUploadBudget = 16;

    public volatile boolean cullEntities;
    public volatile boolean cullBlockEntities;
    public volatile double maxEntityDistSq = 96.0 * 96.0;
    public volatile double maxPassiveDistSq = 64.0 * 64.0;
    public volatile double maxItemStandDistSq = 40.0 * 40.0;
    public volatile double maxBlockEntityDistSq = 64.0 * 64.0;

    public volatile boolean disableEntityShadows;
    public volatile boolean distantGlintCull;
    public volatile double maxGlintDistSq = 24.0 * 24.0;
    public volatile boolean signTextCull;
    public volatile double maxSignDistSq = 20.0 * 20.0;
    public volatile boolean blockBreakParticleCull;
    public volatile boolean fastSkyClouds;

    public volatile int activeParticleCap = 2500;
    public volatile int unfocusedFpsCap = 30;
    public volatile int minimizedFpsCap = 15;
    public volatile boolean fpsStabilizerActive;

    private int lastAppliedBiomeBlend = -1;
    private int animTickCounter;
    private int chunkUploadsThisFrame;

    public void update(Minecraft mc, JayverClientState state) {
        var boost = state.fpsBoostModule();
        var culling = state.entityCullingModule();
        var opt = state.renderOptimizerModule();
        var stab = state.fpsStabilizerModule();

        boolean boostOn = boost.isEnabled();
        String preset = boostOn ? boost.preset() : "Balanced";

        // Base preset values.
        int baseParticles;
        int baseAnimStride;
        int baseChunkBudget;
        int targetBiomeBlend;
        double baseEntityDist;
        double baseBeDist;
        double baseItemDist;
        boolean presetShadowCull;
        boolean presetGlintCull;
        boolean presetSignCull;
        boolean presetBreakCull;
        boolean presetFastSky;

        switch (preset) {
            case "Ultra FPS" -> {
                baseParticles = 400;
                baseAnimStride = 4;
                baseChunkBudget = 4;
                targetBiomeBlend = 0; // 1x1
                baseEntityDist = 48.0;
                baseBeDist = 36.0;
                baseItemDist = 24.0;
                presetShadowCull = true;
                presetGlintCull = true;
                presetSignCull = true;
                presetBreakCull = true;
                presetFastSky = true;
            }
            case "Competitive" -> {
                baseParticles = 1000;
                baseAnimStride = 2;
                baseChunkBudget = 8;
                targetBiomeBlend = 1; // 3x3
                baseEntityDist = 72.0;
                baseBeDist = 48.0;
                baseItemDist = 32.0;
                presetShadowCull = true;
                presetGlintCull = true;
                presetSignCull = true;
                presetBreakCull = false;
                presetFastSky = false;
            }
            default -> { // Balanced
                baseParticles = 2500;
                baseAnimStride = 1;
                baseChunkBudget = 16;
                targetBiomeBlend = 2; // 5x5
                baseEntityDist = 96.0;
                baseBeDist = 64.0;
                baseItemDist = 48.0;
                presetShadowCull = false;
                presetGlintCull = false;
                presetSignCull = false;
                presetBreakCull = false;
                presetFastSky = false;
            }
        }

        // Adaptive FPS Stabilizer.
        boolean stabOn = stab.isEnabled() && stab.autoTrim();
        int floor = stab.targetFloor();
        int low1Pct = (int) Math.round(state.telemetry().snapshot().fps1PctLow());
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

        // Apply fast biome blend safely when preset changes (never fight user if boost is OFF).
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

        // Entity & block entity culling.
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
        maxPassiveDistSq = Math.min(entDist, baseEntityDist) * Math.min(entDist, baseEntityDist);
        maxBlockEntityDistSq = beDist * beDist;
        maxItemStandDistSq = itemDist * itemDist;

        // Render optimizer toggles (preset OR explicit module toggle).
        boolean optOn = opt.isEnabled();
        disableEntityShadows = state.config().client.disableEntityShadows
                || (boostOn && presetShadowCull)
                || (optOn && opt.disableEntityShadows());
        distantGlintCull = (boostOn && presetGlintCull) || (optOn && opt.distantGlintCull());
        double gDist = optOn ? opt.glintDistance() : 24.0;
        maxGlintDistSq = gDist * gDist;
        signTextCull = (boostOn && presetSignCull) || (optOn && opt.signTextCull());
        double sDist = optOn ? opt.signDistance() : 20.0;
        maxSignDistSq = sDist * sDist;
        blockBreakParticleCull = (boostOn && presetBreakCull) || (optOn && opt.blockBreakParticleCull());
        fastSkyClouds = (boostOn && presetFastSky) || (optOn && opt.fastSkyClouds());

        activeParticleCap = stabilizer.scaleParticleCap(baseParticles);

        // Keep async occlusion culler fed.
        OcclusionCuller.instance().submitFrame(mc, cullEntities, cullBlockEntities, maxEntityDistSq);
    }

    public boolean shouldTickTextureAnimations() {
        if (!smartAnimations || animTickStride <= 1) {
            return true;
        }
        animTickCounter++;
        return (animTickCounter % animTickStride) == 0;
    }

    public void beginFrame() {
        chunkUploadsThisFrame = 0;
    }

    public boolean allowChunkUpload() {
        if (!PerfCompat.shouldManageChunkBudget() || chunkUploadBudget >= 64) {
            return true;
        }
        chunkUploadsThisFrame++;
        return chunkUploadsThisFrame <= chunkUploadBudget;
    }

    public double stabilizerQuality() {
        return stabilizer.qualityFactor();
    }

    public void reset() {
        stabilizer.reset();
        lastAppliedBiomeBlend = -1;
        OcclusionCuller.instance().reset();
    }
}
