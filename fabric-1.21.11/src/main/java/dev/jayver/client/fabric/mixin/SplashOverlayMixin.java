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

        // Responsive hairline progress bar centred in the lower third (kept in
        // lockstep with the MC 26.3 splash): max 240 GUI units, 38% of width,
        // 3px hairline — clean at GUI Scale 2x-4x.
        int barWidth = Math.min(240, (int) (w * 0.38));
        int barX = (w - barWidth) / 2;
        int barY = h * 2 / 3;
        context.fill(barX, barY, barX + barWidth, barY + 3,
                Theme.withAlphaScale(0x66FFFFFF, alpha));
        float clamped = Math.max(0.0f, Math.min(1.0f, progress));
        int fillWidth = (int) Math.floor(clamped * barWidth);
        if (fillWidth > 0) {
            context.fill(barX, barY, barX + fillWidth, barY + 3,
                    Theme.withAlphaScale(Theme.TEXT_PRIMARY, alpha));
        }

        // Wordmark above the bar; scale is width-clamped so it never overflows.
        var matrices = context.getMatrices();
        String word = "JAYVER";
        int wordWidth = client.textRenderer.getWidth(word);
        float scale = Math.min(2.6f, (w * 0.62f) / Math.max(1, wordWidth));
        matrices.pushMatrix();
        matrices.translate((w - wordWidth * scale) / 2.0f, barY - 58.0f);
        matrices.scale(scale, scale);
        context.drawText(client.textRenderer, word, 0, 0,
                Theme.withAlphaScale(Theme.TEXT_PRIMARY, alpha), false);
        matrices.popMatrix();

        // Caption below the bar.
        String caption = "JAYVER CLIENT \u00b7 LOADING";
        int captionWidth = client.textRenderer.getWidth(caption);
        context.drawText(client.textRenderer, caption, (w - captionWidth) / 2, barY + 14,
                Theme.withAlphaScale(Theme.TEXT_MUTED, alpha), false);
    }
}
