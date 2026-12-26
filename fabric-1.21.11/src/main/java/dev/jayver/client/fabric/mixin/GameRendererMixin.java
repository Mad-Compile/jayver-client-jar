package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * GameRenderer hooks (Yarn 1.21.11): Smooth Zoom, Fullbright, scalable No Hurt
 * Cam (0–100%), and Viewmodel Tweak view bobbing toggle.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void jayver$smoothZoom(Camera camera, float tickDelta, boolean changingFov,
                                   CallbackInfoReturnable<Float> cir) {
        if (!changingFov) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        cir.setReturnValue(state.zoomModule().computeFov(cir.getReturnValueF()));
    }

    @Inject(method = "getNightVisionStrength", at = @At("RETURN"), cancellable = true)
    private void jayver$fullbright(LivingEntity entity, float tickDelta,
                                   CallbackInfoReturnable<Float> cir) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.fullbrightModule().isEnabled()) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$noHurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.noHurtCamModule().isEnabled()
                && state.noHurtCamModule().settings().getInt("intensity") <= 0) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$disableViewBob(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.viewmodelTweakModule().isEnabled()
                && state.viewmodelTweakModule().settings().getBoolean("disableViewBob")) {
            ci.cancel();
        }
    }
}
