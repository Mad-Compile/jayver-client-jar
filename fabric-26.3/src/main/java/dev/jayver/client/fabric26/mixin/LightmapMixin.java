package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.Lightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Fullbright — forces the night-vision factor to 1.0 in the lightmap UBO
 * (MC 26.3).
 *
 * <p>26.3 rename: Yarn {@code LightTexture#updateLightTexture} is now
 * {@code Lightmap#render(LightmapRenderState)}, which writes its uniforms
 * through a {@code Std140Builder} chain in a fixed order:
 * skyFactor (0), blockFactor (1), <b>nightVisionEffectIntensity (2)</b>,
 * darknessEffectScale (3), bossOverlayWorldDarkening (4), brightness (5) —
 * so the night-vision factor is {@code putFloat} ordinal 2 here (it was
 * ordinal 3 of the four in the old pipeline).</p>
 */
@Mixin(Lightmap.class)
public abstract class LightmapMixin {

    @ModifyArg(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                    ordinal = 2
            ),
            index = 0
    )
    private float jayver$fullbrightNightVisionFactor(float nightVisionFactor) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.fullbrightModule().isEnabled()) {
            return 1.0F;
        }
        return nightVisionFactor;
    }
}
