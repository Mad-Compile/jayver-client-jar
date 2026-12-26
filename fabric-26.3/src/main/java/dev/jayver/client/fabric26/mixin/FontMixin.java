package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pure-ASCII fast-path for {@link Font#bidirectionalShaping(String)} and
 * bounded zero-allocation render-thread cache for {@link Font#width(String)}.
 */
@Mixin(Font.class)
public abstract class FontMixin {

    @Inject(method = "bidirectionalShaping", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$asciiBidiFastPath(String text, CallbackInfoReturnable<String> cir) {
        if (!JayverPulse.SAFE_MODE && JayverPulse.isPlainAscii(text)) {
            cir.setReturnValue(text);
        }
    }

    @Inject(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cachedWidthHead(String text, CallbackInfoReturnable<Integer> cir) {
        int cached = JayverPulse.getCachedWidth((Font) (Object) this, text);
        if (cached >= 0) {
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "width(Ljava/lang/String;)I", at = @At("RETURN"), require = 0)
    private void jayver$cachedWidthStore(String text, CallbackInfoReturnable<Integer> cir) {
        JayverPulse.putCachedWidth((Font) (Object) this, text, cir.getReturnValueI());
    }
}
