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
 * Safe dynamic FPS limiter: caps framerate to 15 FPS when unfocused and 1 FPS
 * when minimized, leaving focused title/menu screens uncapped so 144Hz+
 * displays stay fluid. Automatically yields if {@code dynamic_fps} is loaded.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {

    @Unique
    private static final boolean JAYVER_HAS_DYNAMIC_FPS =
            FabricLoader.getInstance().isModLoaded("dynamic_fps");

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$capIdleFps(CallbackInfoReturnable<Integer> cir) {
        if (JAYVER_HAS_DYNAMIC_FPS || minecraft == null) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.config().client.dynamicFpsLimiter) {
            return;
        }
        Window window = minecraft.getWindow();
        if (window == null) {
            return;
        }
        int original = cir.getReturnValueI();
        int cap = original;
        if (window.isIconified()) {
            cap = Math.min(cap, 1);
        } else if (!minecraft.isWindowActive()) {
            cap = Math.min(cap, 15);
        }
        if (cap < original) {
            cir.setReturnValue(cap);
        }
    }
}
