package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.jayver.client.fabric26.InputCodeMapper;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.JayverKeybinds;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dispatches raw key press/release events to per-module Jayver keybinds (MC 26.3).
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), require = 0)
    private void jayver$moduleKeybind(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (action == InputConstants.REPEAT) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        int canonical = InputCodeMapper.sdlToGlfwKey(event.key());
        JayverKeybinds.onRawInput(Minecraft.getInstance(), state, canonical, false, action == InputConstants.PRESS);
    }
}
