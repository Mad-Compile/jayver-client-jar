package dev.jayver.client.fabric.mixin;

import com.mojang.blaze3d.buffers.Std140Builder;
import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Fullbright hook into the lightmap upload.
 *
 * <p>{@code LightmapTextureManager#update} packs the lightmap uniforms in
 * {@code LightmapInfo} order; the fourth float is the night-vision factor.
 * Vanilla only computes a non-zero value while the Night Vision effect is
 * active, so the existing {@code GameRenderer#getNightVisionStrength} hook
 * alone would never fire in a dark cave. Forcing this uniform to {@code 1.0}
 * while Fullbright is enabled takes the exact vanilla night-vision path in
 * {@code lightmap.fsh} — full brightness without requiring the effect.</p>
 */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapTextureManagerMixin {

    @ModifyArg(method = "update",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                    ordinal = 3),
            index = 0)
    private float jayver$fullbrightNightVisionFactor(float nightVisionFactor) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.fullbrightModule().isEnabled()) {
            return 1.0F;
        }
        return nightVisionFactor;
    }
}
