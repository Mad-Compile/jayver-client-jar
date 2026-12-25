package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.Window;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Safe dynamic FPS limiter (MC 26.3): throttles to 15 FPS when unfocused and
 * 1 FPS when minimized with instant zero-latency wake on focus return.
 * Automatically yields if {@code dynamic_fps} is installed.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {

    @Unique
    private static final boolean JAYVER_HAS_DYNAMIC_FPS =
            FabricLoader.getInstance().isModLoaded("dynamic_fps");

    @Unique
    private boolean jayver$wasThrottled;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$capIdleFps(CallbackInfoReturnable<Integer> cir) {
        if (JAYVER_HAS_DYNAMIC_FPS || minecraft == null) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            jayver$wasThrottled = false;
            return;
        }
        boolean capEnabled = state.config().client.dynamicFpsLimiter || state.fpsStabilizerModule().isEnabled();
        if (!capEnabled) {
            jayver$wasThrottled = false;
            return;
        }
        Window window = minecraft.getWindow();
        if (window == null) {
            return;
        }
        boolean iconified = window.isIconified();
        boolean active = minecraft.isWindowActive();
        if (!iconified && active) {
            // Instant wake on focus regain — return the full uncapped/user framerate limit.
            if (jayver$wasThrottled) {
                jayver$wasThrottled = false;
            }
            return;
        }
        int original = cir.getReturnValueI();
        if (original <= 0) {
            return;
        }
        int cap = iconified ? state.perf().minimizedFpsCap : state.perf().unfocusedFpsCap;
        if (cap < original) {
            jayver$wasThrottled = true;
            cir.setReturnValue(cap);
        }
    }
}
