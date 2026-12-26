package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.JayverKeybinds;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dispatches raw key press/release events to per-module Jayver keybinds (Yarn 1.21.11).
 */
@Mixin(Keyboard.class)
public abstract class KeyboardMixin {

    @Inject(method = "onKey", at = @At("HEAD"), require = 0)
    private void jayver$moduleKeybind(long window, int action, KeyInput input, CallbackInfo ci) {
        if (action == GLFW.GLFW_REPEAT) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        JayverKeybinds.onRawInput(MinecraftClient.getInstance(), state, input.key(), false, action == GLFW.GLFW_PRESS);
    }
}
