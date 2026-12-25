package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.PerfCompat;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Throttles animated texture atlas frame cycling/uploads to save GPU bandwidth
 * on integrated GPUs. Yields automatically if Sodium is installed.
 */
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {

    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$smartAnimationStride(CallbackInfo ci) {
        if (!PerfCompat.shouldManageAnimations()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && !state.perf().shouldTickTextureAnimations()) {
            ci.cancel();
        }
    }
}
