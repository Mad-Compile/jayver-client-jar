package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hit Color (Yarn 1.21.11) — applies custom damage tint on hurt entities.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<S extends LivingEntityRenderState> {

    @Inject(method = "getMixColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$hitColor(S state, CallbackInfoReturnable<Integer> cir) {
        JayverClientState jstate = JayverClientMod.state();
        if (jstate == null || !jstate.hitColorModule().isEnabled() || !state.hurt) {
            return;
        }
        cir.setReturnValue(jstate.hitColorModule().tintArgb());
    }
}
