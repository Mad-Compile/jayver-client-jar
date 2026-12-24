package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.InputCodeMapper;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.JayverKeybinds;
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
 * Mouse hooks (MC 26.3): CPS sampling, per-module mouse binds (incl. M4/M5),
 * scroll-wheel zoom adjustment, and Freelook cursor consumption.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "onButton", at = @At("HEAD"), require = 0)
    private void jayver$sampleClick(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int btn = info.button();
        if (action == InputConstants.PRESS) {
            state.clicks().click(btn);
            JayverKeybinds.onRawInput(Minecraft.getInstance(), state,
                    InputCodeMapper.sdlToCanonicalMouse(btn), true, true);
        } else if (action == InputConstants.RELEASE) {
            JayverKeybinds.onRawInput(Minecraft.getInstance(), state,
                    InputCodeMapper.sdlToCanonicalMouse(btn), true, false);
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$zoomScroll(long handle, double xOffset, double yOffset, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        Minecraft client = Minecraft.getInstance();
        if (state != null && client.gui.screen() == null && state.zoomModule().handleScroll(yOffset)) {
            ci.cancel();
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
