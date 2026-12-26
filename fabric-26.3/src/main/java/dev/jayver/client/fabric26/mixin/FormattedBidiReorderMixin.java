package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.perf.JayverPulse;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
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

    private static final Optional<Object> NON_ASCII_SENTINEL = Optional.of(Boolean.FALSE);

    @Inject(method = "reorder", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$asciiReorderFastPath(FormattedText text, boolean defaultRightToLeft,
                                                    CallbackInfoReturnable<FormattedCharSequence> cir) {
        if (JayverPulse.SAFE_MODE || defaultRightToLeft || text == null) {
            return;
        }
        // Single-pass scan: abort immediately on any non-ASCII code unit.
        Optional<Object> nonAscii = text.visit((style, str) ->
                JayverPulse.isAscii(str) ? Optional.empty() : NON_ASCII_SENTINEL, Style.EMPTY);
        if (nonAscii.isPresent()) {
            return;
        }
        // Snapshot immutable spans so the returned FormattedCharSequence is stable across repeated calls.
        List<String> texts = new ArrayList<>(4);
        List<Style> styles = new ArrayList<>(4);
        text.visit((style, str) -> {
            if (!str.isEmpty()) {
                texts.add(str);
                styles.add(style);
            }
            return Optional.empty();
        }, Style.EMPTY);

        if (texts.isEmpty()) {
            cir.setReturnValue(FormattedCharSequence.EMPTY);
            return;
        }
        if (texts.size() == 1) {
            String singleText = texts.get(0);
            Style singleStyle = styles.get(0);
            cir.setReturnValue(sink -> StringDecomposer.iterate(singleText, singleStyle, sink));
            return;
        }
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
