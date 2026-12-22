package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smooth Zoom eases the final FOV returned by {@code GameRenderer#getFov};
 * Fullbright forces night-vision strength to 1.0 while enabled (vanilla
 * behaviour returns untouched when the module is off).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void jayver$smoothZoom(Camera camera, float tickDelta, boolean changingFov,
                                   CallbackInfoReturnable<Float> cir) {
        if (!changingFov) {
            // Vanilla passes changingFov=false for hand/item FOV — leave it undistorted.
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
}
