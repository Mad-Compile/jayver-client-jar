package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright + dirty-checked lightmap upload guard (MC 26.3).
 *
 * <p>Forces {@code nightVisionEffectIntensity = 1.0F} when Fullbright is
 * enabled, and snapshots all extracted lightmap fields as primitives (zero
 * allocation) so redundant GPU UBO uploads are skipped whenever lighting
 * inputs, gamma, and effects haven't changed beyond epsilon.</p>
 */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {

    @Unique private static final float JAYVER_EPS = 1.0e-4f;

    @Unique private static boolean jayver$fullbrightWasOn;
    @Unique private static boolean jayver$hasSnapshot;

    @Unique private static float jayver$lastBlockFactor;
    @Unique private static float jayver$lastSkyFactor;
    @Unique private static float jayver$lastBrightness;
    @Unique private static float jayver$lastDarkness;
    @Unique private static float jayver$lastNightVision;
    @Unique private static float jayver$lastBossDarkening;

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

        if (toggled) {
            state.needsUpdate = true;
            jayver$fullbrightWasOn = on;
            jayver$snapshot(state);
            return;
        }

        if (jayver$hasSnapshot && jayver$matches(state)) {
            // Skip redundant GPU lightmap UBO upload when extracted values are unchanged.
            state.needsUpdate = false;
        } else {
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
                && vecClose(s.blockLightTint, jayver$lastBlockTintR, jayver$lastBlockTintG, jayver$lastBlockTintB)
                && vecClose(s.skyLightColor, jayver$lastSkyR, jayver$lastSkyG, jayver$lastSkyB)
                && vecClose(s.ambientColor, jayver$lastAmbR, jayver$lastAmbG, jayver$lastAmbB)
                && vecClose(s.nightVisionColor, jayver$lastNvR, jayver$lastNvG, jayver$lastNvB);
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

        if (s.blockLightTint != null) {
            jayver$lastBlockTintR = s.blockLightTint.x();
            jayver$lastBlockTintG = s.blockLightTint.y();
            jayver$lastBlockTintB = s.blockLightTint.z();
        }
        if (s.skyLightColor != null) {
            jayver$lastSkyR = s.skyLightColor.x();
            jayver$lastSkyG = s.skyLightColor.y();
            jayver$lastSkyB = s.skyLightColor.z();
        }
        if (s.ambientColor != null) {
            jayver$lastAmbR = s.ambientColor.x();
            jayver$lastAmbG = s.ambientColor.y();
            jayver$lastAmbB = s.ambientColor.z();
        }
        if (s.nightVisionColor != null) {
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
    private static boolean vecClose(Vector3fc v, float x, float y, float z) {
        if (v == null) {
            return true;
        }
        return close(v.x(), x) && close(v.y(), y) && close(v.z(), z);
    }
}
