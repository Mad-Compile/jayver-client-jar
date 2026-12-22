package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Obsidian JAYVER loading splash behind the vanilla progress bar
 * (MC 26.3 {@code LoadingOverlay}).
 *
 * <p>26.3 rename: Yarn {@code SplashOverlay}/{@code LoadingOverlay.progress}
 * /{@code reloadCompleteTime} are {@code LoadingOverlay},
 * {@code currentProgress} and {@code fadeOutStart}. Requires = 0 so the game
 * still boots if the overlay internals move.</p>
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {

    @Shadow
    private float currentProgress;

    @Shadow
    private long fadeOutStart;

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void jayver$obsidianSplash(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta,
                                       CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.config().client.customSplashScreen) {
            return;
        }

        int screenWidth = context.guiWidth();
        int screenHeight = context.guiHeight();

        // Fade timing: < -1 = not fading, 0..1s = fading in, > 1s = fading out.
        float fadeOut = this.fadeOutStart > -1L
                ? (net.minecraft.util.Util.getMillis() - this.fadeOutStart) / 1000.0F
                : -1.0F;
        float alpha = fadeOut < 0.0F ? 1.0F : (fadeOut <= 1.0F ? 1.0F : Math.max(0.0F, 2.0F - fadeOut));
        if (alpha <= 0.0F) {
            return;
        }

        int overlayAlpha = Math.round(alpha * 0.82F * 255.0F);
        context.fill(0, 0, screenWidth, screenHeight, (overlayAlpha << 24) | 0x060709);

        // Responsive hairline progress bar centred in the lower third. The old
        // 1800x18 GUI units overflowed every screen; width now tracks the
        // GUI-scaled screen (max 240, 38% of width) so it reads the same at
        // GUI Scale 2x-4x.
        int barWidth = Math.min(240, (int) (screenWidth * 0.38));
        int barHeight = 3;
        int x = (screenWidth - barWidth) / 2;
        int y = screenHeight * 2 / 3;
        int barAlpha = (Math.round(alpha * 0.66F * 255.0F) << 24);
        float clampedProgress = Math.max(0.0F, Math.min(1.0F, this.currentProgress));
        int progress = (int) Math.floor(clampedProgress * barWidth);
        context.fill(x, y, x + barWidth, y + barHeight, barAlpha | 0x303339);
        if (progress > 0) {
            context.fill(x, y, x + progress, y + barHeight, barAlpha | 0xC9CED6);
        }

        // JAYVER wordmark, scaled (and width-clamped) above the bar so it can
        // never overflow the screen at any GUI scale.
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        String wordmark = "JAYVER";
        float markScale = Math.min(2.6F, (screenWidth * 0.62F) / Math.max(1, font.width(wordmark)));
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(screenWidth / 2.0F, y - 58.0F);
        matrices.scale(markScale, markScale);
        float markAlpha = alpha * 0.94F;
        int markColor = (Math.round(markAlpha * 255.0F) << 24) | 0xECEFF3;
        context.text(font, wordmark, -font.width(wordmark) / 2, 0, markColor, true);
        matrices.popMatrix();

        int subAlpha = (Math.round(alpha * 0.52F * 255.0F) << 24) | 0x8A929E;
        String subtitle = "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().name();
        context.text(font, subtitle,
                (screenWidth - font.width(subtitle)) / 2, y + 28, subAlpha, false);
    }
}
