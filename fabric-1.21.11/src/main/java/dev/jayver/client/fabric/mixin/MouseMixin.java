package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.JayverKeybinds;
import dev.jayver.client.fabric.freelook.FreelookState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mouse hooks (Yarn 1.21.11): CPS sampling, per-module mouse binds (incl. M4/M5),
 * scroll-wheel zoom adjustment, and Freelook cursor consumption.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {

    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void jayver$sampleClick(long window, MouseInput input, int action, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        int btn = input.button();
        if (action == GLFW.GLFW_PRESS) {
            state.clicks().click(btn);
            JayverKeybinds.onRawInput(MinecraftClient.getInstance(), state, btn, true, true);
        } else if (action == GLFW.GLFW_RELEASE) {
            JayverKeybinds.onRawInput(MinecraftClient.getInstance(), state, btn, true, false);
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        MinecraftClient client = MinecraftClient.getInstance();
        if (state != null && client.currentScreen == null && state.zoomModule().handleScroll(vertical)) {
            ci.cancel();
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
