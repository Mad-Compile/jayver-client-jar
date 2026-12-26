package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.PerfCompat;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Throttles animated texture atlas frame cycling/uploads independently per
 * {@link TextureAtlas} instance (avoiding cross-atlas modulo aliasing) and
 * skips all animation uploads while the game window is minimized.
 * Yields automatically if Sodium is installed.
 */
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {

    @Unique
    private int jayver$animTick;

    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$smartAnimationStride(CallbackInfo ci) {
        if (dev.jayver.client.fabric26.perf.JayverPulse.SAFE_MODE || !PerfCompat.shouldManageAnimations()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            Window window = mc.getWindow();
            if (window != null && window.isIconified()) {
                ci.cancel();
                return;
            }
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.smartAnimations || perf.animTickStride <= 1) {
            return;
        }
        jayver$animTick++;
        if ((jayver$animTick % perf.animTickStride) != 0) {
            ci.cancel();
        }
    }
}
