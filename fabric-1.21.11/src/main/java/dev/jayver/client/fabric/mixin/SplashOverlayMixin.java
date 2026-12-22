package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws Jayver's obsidian loading screen over the vanilla splash: centered
 * JAYVER wordmark, 2px silver-white progress bar, {@code JAYVER CLIENT ·
 * LOADING} caption, fading out on top of vanilla's own grace-period fade.
 * {@code require = 0}: optional visual hook with a clean vanilla fallback.
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {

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

        MinecraftClient client = MinecraftClient.getInstance();
        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();
        long now = Util.getMeasuringTimeMs();

        // Mirror vanilla's timing: solid while loading, 1s fade after reload
        // completes, gone after the second second.
        float fadeOut = reloadCompleteTime > -1L
                ? (now - reloadCompleteTime) / 1000.0f
                : -1.0f;
        float alpha = fadeOut < 0.0f ? 1.0f : fadeOut <= 1.0f ? 1.0f : Math.max(0.0f, 2.0f - fadeOut);
        if (alpha <= 0.01f) {
            return;
        }

        context.createNewRootLayer();
        context.fill(0, 0, w, h, Theme.withAlphaScale(Theme.OBSIDIAN, alpha));

        // Wordmark.
        var matrices = context.getMatrices();
        float scale = 2.6f;
        String word = "JAYVER";
        int wordWidth = client.textRenderer.getWidth(word);
        matrices.pushMatrix();
        matrices.translate((w - wordWidth * scale) / 2.0f, h * 0.40f);
        matrices.scale(scale, scale);
        context.drawText(client.textRenderer, word, 0, 0,
                Theme.withAlphaScale(Theme.TEXT_PRIMARY, alpha), false);
        matrices.popMatrix();

        // 2px silver-white progress bar.
        int barWidth = Math.min(320, (int) (w * 0.35));
        int barX = (w - barWidth) / 2;
        int barY = (int) (h * 0.56);
        context.fill(barX, barY, barX + barWidth, barY + 2,
                Theme.withAlphaScale(0x66FFFFFF, alpha));
        float clamped = Math.max(0.0f, Math.min(1.0f, progress));
        int fillWidth = (int) ((barWidth - 2) * clamped);
        context.fill(barX + 1, barY, barX + 1 + fillWidth, barY + 2,
                Theme.withAlphaScale(Theme.TEXT_PRIMARY, alpha));

        // Caption.
        String caption = "JAYVER CLIENT \u00b7 LOADING";
        int captionWidth = client.textRenderer.getWidth(caption);
        context.drawText(client.textRenderer, caption, (w - captionWidth) / 2, barY + 14,
                Theme.withAlphaScale(Theme.TEXT_MUTED, alpha), false);
    }
}
