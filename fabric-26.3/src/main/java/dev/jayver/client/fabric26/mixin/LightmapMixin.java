package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import java.lang.ref.WeakReference;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright + dirty-checked lightmap upload guard (MC 26.3).
 *
 * <p>Lets vanilla {@link LightmapRenderStateExtractor#extract} run on every
 * frame when {@code needsUpdate} is set so sunrise/sunset, lightning, flicker,
 * underwater transitions, and Darkness/Blindness never stutter or lag. At
 * {@code TAIL}, forces {@code nightVisionEffectIntensity = 1.0F} when Fullbright
 * is enabled and skips redundant GPU UBO uploads strictly when all extracted
 * lightmap fields match the previous primitive snapshot.</p>
 */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {

    @Unique private static final float JAYVER_EPS = 1.0e-4f;

    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean needsUpdate;

    @Unique private static boolean jayver$fullbrightWasOn;
    @Unique private static boolean jayver$hasSnapshot;
    @Unique private static WeakReference<Object> jayver$lastLevelRef = new WeakReference<>(null);
    @Unique private static double jayver$lastGamma = Double.NaN;

    @Unique private static float jayver$lastBlockFactor;
    @Unique private static float jayver$lastSkyFactor;
    @Unique private static float jayver$lastBrightness;
    @Unique private static float jayver$lastDarkness;
    @Unique private static float jayver$lastNightVision;
    @Unique private static float jayver$lastBossDarkening;

    @Unique private static boolean jayver$hasBlockTint, jayver$hasSkyColor, jayver$hasAmbColor, jayver$hasNvColor;
    @Unique private static float jayver$lastBlockTintR, jayver$lastBlockTintG, jayver$lastBlockTintB;
    @Unique private static float jayver$lastSkyR, jayver$lastSkyG, jayver$lastSkyB;
    @Unique private static float jayver$lastAmbR, jayver$lastAmbG, jayver$lastAmbB;
    @Unique private static float jayver$lastNvR, jayver$lastNvG, jayver$lastNvB;

    @Inject(method = "extract", at = @At("TAIL"), require = 0)
    private void jayver$fullbrightAndDirtyCheck(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        JayverClientState client = JayverClient26Mod.state();
        boolean on = client != null && client.fullbrightModule().isEnabled();
        boolean toggled = on != jayver$fullbrightWasOn;

        if (!state.needsUpdate && !toggled) {
            return;
        }
        if (on) {
            state.nightVisionEffectIntensity = 1.0F;
        }

        Object level = this.minecraft != null ? this.minecraft.level : null;
        double gamma = (this.minecraft != null && this.minecraft.options != null)
                ? this.minecraft.options.gamma().get() : Double.NaN;

        if (toggled || level != jayver$lastLevelRef.get()) {
            if (toggled && !state.needsUpdate) {
                // Ensure the next frame re-extracts real lighting (e.g. turning Fullbright off while idle).
                this.needsUpdate = true;
            }
            state.needsUpdate = true;
            jayver$fullbrightWasOn = on;
            if (level != jayver$lastLevelRef.get()) {
                jayver$lastLevelRef = level == null ? new WeakReference<>(null) : new WeakReference<>(level);
            }
            jayver$lastGamma = gamma;
            jayver$snapshot(state);
            return;
        }

        if (jayver$hasSnapshot && gamma == jayver$lastGamma && jayver$matches(state)) {
            state.needsUpdate = false;
        } else {
            jayver$lastGamma = gamma;
            jayver$snapshot(state);
        }
    }

    @Unique
    private static boolean jayver$matches(LightmapRenderState s) {
        return close(s.blockFactor, jayver$lastBlockFactor)
                && close(s.skyFactor, jayver$lastSkyFactor)
                && close(s.brightness, jayver$lastBrightness)
                && close(s.darknessEffectScale, jayver$lastDarkness)
                && close(s.nightVisionEffectIntensity, jayver$lastNightVision)
                && close(s.bossOverlayWorldDarkening, jayver$lastBossDarkening)
                && vecClose(s.blockLightTint, jayver$hasBlockTint, jayver$lastBlockTintR, jayver$lastBlockTintG, jayver$lastBlockTintB)
                && vecClose(s.skyLightColor, jayver$hasSkyColor, jayver$lastSkyR, jayver$lastSkyG, jayver$lastSkyB)
                && vecClose(s.ambientColor, jayver$hasAmbColor, jayver$lastAmbR, jayver$lastAmbG, jayver$lastAmbB)
                && vecClose(s.nightVisionColor, jayver$hasNvColor, jayver$lastNvR, jayver$lastNvG, jayver$lastNvB);
    }

    @Unique
    private static void jayver$snapshot(LightmapRenderState s) {
        jayver$hasSnapshot = true;
        jayver$lastBlockFactor = s.blockFactor;
        jayver$lastSkyFactor = s.skyFactor;
        jayver$lastBrightness = s.brightness;
        jayver$lastDarkness = s.darknessEffectScale;
        jayver$lastNightVision = s.nightVisionEffectIntensity;
        jayver$lastBossDarkening = s.bossOverlayWorldDarkening;

        jayver$hasBlockTint = s.blockLightTint != null;
        if (jayver$hasBlockTint) {
            jayver$lastBlockTintR = s.blockLightTint.x();
            jayver$lastBlockTintG = s.blockLightTint.y();
            jayver$lastBlockTintB = s.blockLightTint.z();
        }
        jayver$hasSkyColor = s.skyLightColor != null;
        if (jayver$hasSkyColor) {
            jayver$lastSkyR = s.skyLightColor.x();
            jayver$lastSkyG = s.skyLightColor.y();
            jayver$lastSkyB = s.skyLightColor.z();
        }
        jayver$hasAmbColor = s.ambientColor != null;
        if (jayver$hasAmbColor) {
            jayver$lastAmbR = s.ambientColor.x();
            jayver$lastAmbG = s.ambientColor.y();
            jayver$lastAmbB = s.ambientColor.z();
        }
        jayver$hasNvColor = s.nightVisionColor != null;
        if (jayver$hasNvColor) {
            jayver$lastNvR = s.nightVisionColor.x();
            jayver$lastNvG = s.nightVisionColor.y();
            jayver$lastNvB = s.nightVisionColor.z();
        }
    }

    @Unique
    private static boolean close(float a, float b) {
        return Math.abs(a - b) <= JAYVER_EPS;
    }

    @Unique
    private static boolean vecClose(Vector3fc v, boolean had, float x, float y, float z) {
        if (v == null) {
            return !had;
        }
        return had && close(v.x(), x) && close(v.y(), y) && close(v.z(), z);
    }
}
