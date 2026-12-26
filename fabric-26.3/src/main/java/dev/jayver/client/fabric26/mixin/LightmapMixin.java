package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.world.effect.MobEffects;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright + dirty-checked lightmap extraction and upload guard (MC 26.3).
 *
 * <p>Forces {@code nightVisionEffectIntensity = 1.0F} when Fullbright is active.
 * Once pinned (no darkness/blindness/boss darkening, unchanged dimension and
 * gamma), skips redundant CPU extraction 19 out of 20 frames and skips GPU UBO
 * uploads whenever extracted values match the cached primitive snapshot.</p>
 */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {

    @Unique private static final float JAYVER_EPS = 1.0e-4f;

    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean needsUpdate;

    @Unique private static boolean jayver$fullbrightWasOn;
    @Unique private static boolean jayver$hasSnapshot;
    @Unique private static Object jayver$lastLevel;
    @Unique private static double jayver$lastGamma = Double.NaN;
    @Unique private static int jayver$pinSkipCounter;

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

    @Inject(method = "extract", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$skipPinnedFullbright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        if (!this.needsUpdate || !jayver$fullbrightWasOn || !jayver$hasSnapshot) {
            return;
        }
        JayverClientState client = JayverClient26Mod.state();
        if (client == null || !client.fullbrightModule().isEnabled()) {
            return;
        }
        if (this.minecraft == null || this.minecraft.level == null || this.minecraft.player == null) {
            return;
        }
        if (this.minecraft.level != jayver$lastLevel
                || this.minecraft.player.hasEffect(MobEffects.DARKNESS)
                || this.minecraft.player.hasEffect(MobEffects.BLINDNESS)
                || jayver$lastDarkness > JAYVER_EPS
                || jayver$lastBossDarkening > JAYVER_EPS) {
            return;
        }
        double gamma = this.minecraft.options.gamma().get();
        if (gamma != jayver$lastGamma) {
            return;
        }
        // Re-validate once every 20 calls so rare world/boss darkening events still update promptly.
        if (++jayver$pinSkipCounter < 20) {
            state.needsUpdate = false;
            ci.cancel();
        } else {
            jayver$pinSkipCounter = 0;
        }
    }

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

        if (toggled || level != jayver$lastLevel) {
            state.needsUpdate = true;
            jayver$fullbrightWasOn = on;
            jayver$lastLevel = level;
            jayver$lastGamma = gamma;
            jayver$pinSkipCounter = 0;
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
