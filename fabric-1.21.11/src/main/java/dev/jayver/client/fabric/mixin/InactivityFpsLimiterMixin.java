package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Safe dynamic FPS limiter: caps framerate to 15 FPS when unfocused, 1 FPS when
 * minimized, and 60 FPS on title/menu screens. Automatically yields if the
 * {@code dynamic_fps} mod is installed.
 */
@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {

    @Unique
    private static final boolean JAYVER_HAS_DYNAMIC_FPS =
            FabricLoader.getInstance().isModLoaded("dynamic_fps");

    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "update", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$capIdleFps(CallbackInfoReturnable<Integer> cir) {
        if (JAYVER_HAS_DYNAMIC_FPS || client == null) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.dynamicFpsLimiter) {
            return;
        }
        Window window = client.getWindow();
        if (window == null) {
            return;
        }
        int original = cir.getReturnValueI();
        int cap = original;
        if (window.isMinimized()) {
            cap = Math.min(cap, 1);
        } else if (!client.isWindowFocused()) {
            cap = Math.min(cap, 15);
        } else if (client.world == null && client.currentScreen != null) {
            cap = Math.min(cap, 60);
        }
        if (cap < original) {
            cir.setReturnValue(cap);
        }
    }
}
