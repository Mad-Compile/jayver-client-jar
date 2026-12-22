package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * GameRenderer hooks (MC 26.3).
 *
 * <p>Fullbright part two: forces {@code getNightVisionScale} to 1.0 while the
 * module is enabled (26.3 rename of the old {@code getNightVisionStrength}).
 * The primary uniform-level hook lives in {@link LightmapMixin}.</p>
 *
 * <p>Note: smooth zoom no longer targets this class — in 26.3 the game FOV is
 * computed by {@code Camera#calculateFov}, hooked from {@link CameraMixin}.</p>
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "getNightVisionScale", at = @At("RETURN"), cancellable = true)
    private static void jayver$fullbrightNightVisionScale(LivingEntity camera, float a,
                                                          CallbackInfoReturnable<Float> cir) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.fullbrightModule().isEnabled()) {
            cir.setReturnValue(1.0F);
        }
    }

    /**
     * No Hurt Cam — cancels the damage (and death) camera tilt while the
     * module is enabled. {@code bobHurt} only ever applies tilt, so a HEAD
     * cancel leaves view bobbing and everything else intact.
     */
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$noHurtCam(CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.noHurtCamModule().isEnabled()) {
            ci.cancel();
        }
    }
}
