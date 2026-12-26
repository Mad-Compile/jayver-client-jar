package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.freelook.FreelookState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Camera hooks (MC 26.3).
 *
 * <ul>
 *   <li><b>Freelook</b> — injects right after every {@code setRotation(FF)} in
 *       {@code Camera#alignWithEntity(float)} (the 26.3 replacement for the old
 *       {@code update}/{@code setup} path; same three call sites: mount, main
 *       and mirrored) and re-applies the orbit yaw/pitch so the player body
 *       never turns. The third-person pull-back comes from the forced
 *       CameraType, exactly like vanilla.</li>
 *   <li><b>Smooth Zoom</b> — eases the game FOV at
 *       {@code Camera#calculateFov(float)} RETURN. The hand/HUD FOV lives in
 *       the separate {@code calculateHudFov} path, which stays undistorted —
 *       the old {@code changingFov=false} guard.</li>
 * </ul>
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract net.minecraft.world.phys.Vec3 position();

    @Shadow
    public abstract org.joml.Vector3fc forwardVector();

    @Inject(method = "alignWithEntity", at = @At("TAIL"), require = 0)
    private void jayver$cacheCameraPose(float partialTicks, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.perf().updateCamera(this.position(), this.forwardVector());
        }
    }

    @Inject(
            method = "alignWithEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;setRotation(FF)V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void jayver$freelookRotation(float partialTicks, CallbackInfo ci) {
        if (!FreelookState.active()) {
            return;
        }
        setRotation(FreelookState.yaw(), FreelookState.pitch());
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$smoothZoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        cir.setReturnValue(state.zoomModule().computeFov(cir.getReturnValueF()));
    }
}
