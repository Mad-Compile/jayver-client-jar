package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Low Fire (MC 26.3) — cancels the first-person fire quad submission inside
 * {@code ScreenEffectRenderer#submitFire}. Water, wall and item-popup overlays
 * are rendered by separate helpers and stay untouched.
 *
 * <p>{@code require = 0}: optional visual hook with a clean vanilla fallback.</p>
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {

    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$lowFire(PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                       TextureAtlasSprite sprite, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.lowFireModule().isEnabled()) {
            ci.cancel();
        }
    }
}
