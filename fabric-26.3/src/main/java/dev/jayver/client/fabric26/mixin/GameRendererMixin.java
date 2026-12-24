package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GameRenderer hooks (MC 26.3): scalable No Hurt Cam (0–100%) and Viewmodel
 * Tweak view bobbing toggle.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$noHurtCam(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.noHurtCamModule().isEnabled()
                && state.noHurtCamModule().settings().getInt("intensity") <= 0) {
            ci.cancel();
        }
    }

    @ModifyArg(
            method = "bobHurt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V"
            ),
            index = 1,
            require = 0
    )
    private float jayver$scaleHurtCam(float degrees) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.noHurtCamModule().isEnabled()) {
            return degrees;
        }
        return degrees * state.noHurtCamModule().tiltScale();
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$disableViewBob(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.viewmodelTweakModule().isEnabled()
                && state.viewmodelTweakModule().settings().getBoolean("disableViewBob")) {
            ci.cancel();
        }
    }
}
