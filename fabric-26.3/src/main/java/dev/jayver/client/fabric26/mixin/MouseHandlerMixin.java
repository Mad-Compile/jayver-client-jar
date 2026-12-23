package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.freelook.FreelookState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mouse hooks (MC 26.3).
 *
 * <ul>
 *   <li><b>CPS sampling</b> — counts GLFW presses from
 *       {@code MouseHandler#onButton(long, MouseButtonInfo, int)}
 *       (26.3 rename of {@code onMouseButton}; button codes stay GLFW-style:
 *       0 = LMB, 1 = RMB).</li>
 *   <li><b>Freelook</b> — injects at the head of
 *       {@code MouseHandler#handleAccumulatedMovement()}, which runs once per
 *       frame from the Minecraft loop (the 26.3 replacement for
 *       {@code updateMouse(double)}): applies the orbit look from the
 *       accumulated deltas, zeroes them and cancels, so the player body never
 *       turns — exactly like the old cursor-delta consumption.</li>
 * </ul>
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "onButton", at = @At("HEAD"), require = 0)
    private void jayver$sampleClick(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (action != InputConstants.PRESS) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.clicks().click(info.button());
        }
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$freelookLook(CallbackInfo ci) {
        if (!FreelookState.active()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        double sensitivity = client.options != null ? client.options.sensitivity().get() : 0.5;
        FreelookState.applyLook(this.accumulatedDX, this.accumulatedDY, sensitivity);
        this.accumulatedDX = 0.0;
        this.accumulatedDY = 0.0;
        ci.cancel();
    }
}
