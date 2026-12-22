package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GameRenderer hooks (MC 26.3).
 *
 * <p><b>Removed:</b> the old Fullbright second stage injected
 * {@code getNightVisionScale} — that method does not exist in 26.3 and was
 * the boot crash ({@code InvalidInjectionException ... No refMap loaded}).
 * Fullbright on 26.3 lives entirely in {@link LightmapMixin}.</p>
 *
 * <p><b>No Hurt Cam</b> — cancels the damage (and death) camera tilt while
 * the module is enabled. {@code bobHurt(CameraRenderState, PoseStack)} is the
 * vanilla flinch hook (target verified against real 26.3: LiquidBounce
 * injects {@code method = "bobHurt"} with this exact signature); a HEAD
 * cancel leaves view bobbing and everything else intact.
 * {@code require = 0} so a future rename cannot block boot.</p>
 *
 * <p>Note: smooth zoom no longer targets this class — in 26.3 the game FOV
 * is computed by {@code Camera#calculateFov}, hooked from {@link CameraMixin}.</p>
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    /**
     * No Hurt Cam — cancels the damage (and death) camera tilt while the
     * module is enabled. {@code bobHurt} only ever applies tilt, so a HEAD
     * cancel leaves view bobbing and everything else intact.
     */
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$noHurtCam(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.noHurtCamModule().isEnabled()) {
            ci.cancel();
        }
    }
}
