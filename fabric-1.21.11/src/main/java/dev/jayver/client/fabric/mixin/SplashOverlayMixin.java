package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Obsidian JAYVER loading splash (Yarn 1.21.11) — a fully opaque
 * {@code #060709} backdrop (the vanilla Mojang-logo splash can never bleed
 * through), the bundled {@code logo_mark.png} + {@code wordmark.png}
 * textures and a centred 2px hairline progress bar.
 *
 * <p><b>Zero text during reload:</b> the font atlas is not ready while
 * resources load (text would draw as {@code ▯▯} tofu), so the brand artwork
 * is textures only. Fades out in lockstep with vanilla's own
 * {@code reloadCompleteTime} grace-period fade.</p>
 *
 * <p>{@code require = 0}: optional visual hook with a clean vanilla
 * fallback.</p>
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {

    private static final Identifier JAYVER_LOGO =
            Identifier.of("jayver", "textures/gui/logo_mark.png");
    private static final Identifier JAYVER_WORDMARK =
            Identifier.of("jayver", "textures/gui/wordmark.png");

    private static final int LOGO_SIZE = 44;
    private static final int WORDMARK_W = 200;
    private static final int WORDMARK_H = 30; // source 398x60, uniform scale
    private static final int GAP = 10;
    private static final int BAR_GAP = 18;
    private static final int BAR_H = 2;

    @Shadow
    private float progress;

    @Shadow
    private long reloadCompleteTime;

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void jayver$obsidianSplash(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.customSplashScreen) {
            return;
        }

        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();
        long now = Util.getMeasuringTimeMs();

        // Mirror vanilla's timing: solid while loading, 1s hold after reload
        // completes, then a 1s fade to reveal the menu.
        float fadeOut = reloadCompleteTime > -1L ? (now - reloadCompleteTime) / 1000.0f : -1.0f;
        float fade = fadeOut < 0.0f ? 1.0f : fadeOut <= 1.0f ? 1.0f : Math.max(0.0f, 2.0f - fadeOut);
        if (fade <= 0.01f) {
            return;
        }

        context.createNewRootLayer();
        int tint = Theme.withAlphaScale(0xFFFFFFFF, fade);

        // Fully opaque obsidian backdrop while loading.
        context.fill(0, 0, w, h, Theme.withAlphaScale(0xFF060709, fade));

        // Brand stack, centred as one block: logo → wordmark → hairline bar.
        int blockHeight = LOGO_SIZE + GAP + WORDMARK_H + BAR_GAP + BAR_H;
        int top = (h - blockHeight) / 2;
        int centreX = w / 2;

        context.drawTexture(RenderPipelines.GUI_TEXTURED, JAYVER_LOGO,
                centreX - LOGO_SIZE / 2, top,
                0.0f, 0.0f, LOGO_SIZE, LOGO_SIZE, 256, 256, 256, 256, tint);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, JAYVER_WORDMARK,
                centreX - WORDMARK_W / 2, top + LOGO_SIZE + GAP,
                0.0f, 0.0f, WORDMARK_W, WORDMARK_H, 398, 60, 398, 60, tint);

        // Centred 2px hairline progress bar.
        int barWidth = Math.min(240, (int) (w * 0.38));
        int barX = centreX - barWidth / 2;
        int barY = top + LOGO_SIZE + GAP + WORDMARK_H + BAR_GAP;
        context.fill(barX, barY, barX + barWidth, barY + BAR_H,
                Theme.withAlphaScale(0xFFFFFFFF, fade * 0.16f));
        float clamped = Math.max(0.0f, Math.min(1.0f, progress));
        int fill = (int) Math.floor(clamped * barWidth);
        if (fill > 0) {
            context.fill(barX, barY, barX + fill, barY + BAR_H,
                    Theme.withAlphaScale(0xFFF5F5F5, fade));
        }
    }
}
