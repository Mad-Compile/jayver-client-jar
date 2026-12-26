package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure-ASCII fast-path for {@link FormattedBidiReorder#reorder(FormattedText, boolean)}:
 * bypasses ICU {@code Bidi} and {@code ArabicShaping} when rendering LTR pure-ASCII
 * lobby holograms, nametags, and UI labels while preserving exact {@link Style} spans.
 */
@Mixin(FormattedBidiReorder.class)
public abstract class FormattedBidiReorderMixin {

    @Unique private static final Optional<Object> NON_ASCII_SENTINEL = Optional.of(Boolean.FALSE);

    @Inject(method = "reorder", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$asciiReorderFastPath(FormattedText text, boolean defaultRightToLeft,
                                                    CallbackInfoReturnable<FormattedCharSequence> cir) {
        if (JayverPulse.SAFE_MODE || defaultRightToLeft || text == null) {
            return;
        }
        // Single-pass scan using thread-local scratch (zero list/array allocs for 0 or 1 ASCII spans).
        JayverPulse.AsciiScan scan = JayverPulse.acquireAsciiScan();
        Optional<Object> nonAscii = text.visit((style, str) -> {
            if (!JayverPulse.isAscii(str)) {
                return NON_ASCII_SENTINEL;
            }
            if (!str.isEmpty()) {
                if (scan.spanCount == 0) {
                    scan.firstText = str;
                    scan.firstStyle = style;
                }
                scan.spanCount++;
            }
            return Optional.empty();
        }, Style.EMPTY);
        if (nonAscii.isPresent()) {
            scan.reset();
            return;
        }
        int count = scan.spanCount;
        String singleText = scan.firstText;
        Style singleStyle = scan.firstStyle;
        scan.reset();
        if (count == 0) {
            cir.setReturnValue(FormattedCharSequence.EMPTY);
            return;
        }
        if (count == 1) {
            cir.setReturnValue(sink -> StringDecomposer.iterate(singleText, singleStyle, sink));
            return;
        }
        // Multi-span fallback: snapshot immutable spans so repeated iterations stay consistent.
        List<String> texts = new ArrayList<>(count);
        List<Style> styles = new ArrayList<>(count);
        text.visit((style, str) -> {
            if (!str.isEmpty()) {
                texts.add(str);
                styles.add(style);
            }
            return Optional.empty();
        }, Style.EMPTY);
        String[] textArr = texts.toArray(new String[0]);
        Style[] styleArr = styles.toArray(new Style[0]);
        cir.setReturnValue(sink -> {
            for (int i = 0; i < textArr.length; i++) {
                if (!StringDecomposer.iterate(textArr[i], styleArr[i], sink)) {
                    return false;
                }
            }
            return true;
        });
    }
}
