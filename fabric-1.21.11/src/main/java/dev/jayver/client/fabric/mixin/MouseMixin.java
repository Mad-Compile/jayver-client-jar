package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.freelook.FreelookState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * CPS sampling on button presses and freelook camera orbit: while freelook
 * is active the vanilla look update is cancelled, its cursor deltas are
 * consumed by the orbit instead, and the player never turns.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {

    private static final int GLFW_PRESS = 1;

    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void jayver$sampleClick(long window, MouseInput input, int action, CallbackInfo ci) {
        if (action != GLFW_PRESS) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state != null) {
            state.clicks().click(input.button());
        }
    }

    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void jayver$freelookLook(double timeDelta, CallbackInfo ci) {
        if (!FreelookState.active()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        double sensitivity = client.options != null ? client.options.getMouseSensitivity().getValue() : 0.5;
        FreelookState.applyLook(cursorDeltaX, cursorDeltaY, sensitivity);
        cursorDeltaX = 0.0;
        cursorDeltaY = 0.0;
        ci.cancel();
    }
}
