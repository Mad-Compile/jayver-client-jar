package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hit Color (MC 26.3) — applies custom damage tint on hurt entities.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<S extends LivingEntityRenderState> {

    @Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$hitColor(S state, CallbackInfoReturnable<Integer> cir) {
        JayverClientState jstate = JayverClient26Mod.state();
        if (jstate == null || !jstate.hitColorModule().isEnabled() || !state.hasRedOverlay) {
            return;
        }
        cir.setReturnValue(jstate.hitColorModule().tintArgb());
    }
}
