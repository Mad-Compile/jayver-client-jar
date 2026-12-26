package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.Options;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates Jayver Pulse text width, nametag, and downsampled logo caches
 * whenever fonts or resource packs reload.
 */
@Mixin(FontManager.class)
public abstract class FontManagerMixin {

    @Inject(
            method = "apply(Lnet/minecraft/client/gui/font/FontManager$Preparation;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void jayver$clearCachesOnFontApply(CallbackInfo ci) {
        JayverPulse.clearOnReload();
    }

    @Inject(
            method = "updateOptions(Lnet/minecraft/client/Options;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void jayver$clearCachesOnFontOptions(Options options, CallbackInfo ci) {
        JayverPulse.clearWidthCache();
    }
}
