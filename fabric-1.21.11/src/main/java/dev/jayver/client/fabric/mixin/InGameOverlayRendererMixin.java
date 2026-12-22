package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Low Fire (Yarn 1.21.11) — cancels the first-person fire quad submission
 * inside {@code InGameOverlayRenderer#renderFireOverlay}. Water, wall and
 * item-popup overlays are rendered by separate helpers and stay untouched.
 *
 * <p>{@code require = 0}: optional visual hook with a clean vanilla fallback.</p>
 */
@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {

    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$lowFire(CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.lowFireModule().isEnabled()) {
            ci.cancel();
        }
    }
}
