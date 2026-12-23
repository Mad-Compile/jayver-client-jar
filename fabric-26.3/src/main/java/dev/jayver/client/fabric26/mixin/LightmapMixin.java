package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fullbright (MC 26.3) — forces the night-vision factor to 1.0 in the
 * lightmap render state.
 *
 * <p>26.3 builds the lightmap from a render state instead of writing
 * uniforms inline: {@code LightmapRenderStateExtractor#extract(LightmapRenderState,
 * float)} fills the state, then {@code Lightmap#render} consumes it. The
 * former {@code Std140Builder#putFloat} ordinal hook is gone with that
 * pipeline. Target verified against real 26.3 — Salt's fullbright
 * ({@code mods/26.3/saltfullbright}) injects this exact method with this
 * exact signature and sets the same field.</p>
 *
 * <p>{@code needsUpdate} is only bumped on module transitions (mirroring
 * Salt's dirty flag): while Fullbright is on, the night-vision intensity is
 * re-asserted every extract, and the one upload after each toggle guarantees
 * the UBO flips between vanilla and forced values without re-uploading every
 * frame.</p>
 *
 * <p>{@code require = 0}: optional visual hook; the game boots with vanilla
 * lighting if the extractor moves.</p>
 */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {

    @Unique
    private static boolean jayver$fullbrightWasOn;

    @Inject(method = "extract", at = @At("TAIL"), require = 0)
    private void jayver$fullbrightNightVision(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        JayverClientState client = JayverClient26Mod.state();
        boolean on = client != null && client.fullbrightModule().isEnabled();
        if (on) {
            state.nightVisionEffectIntensity = 1.0F;
        }
        if (on != jayver$fullbrightWasOn) {
            // Force the UBO to pick up (or drop) the forced night-vision value.
            state.needsUpdate = true;
            jayver$fullbrightWasOn = on;
        }
    }
}
