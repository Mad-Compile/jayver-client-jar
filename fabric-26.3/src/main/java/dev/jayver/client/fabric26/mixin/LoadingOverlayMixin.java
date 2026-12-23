package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Obsidian JAYVER loading splash (MC 26.3) — a fully opaque {@code #060709}
 * backdrop (the vanilla Mojang-logo reload screen can never bleed through),
 * the bundled {@code logo_mark.png} + {@code wordmark.png} textures and a
 * centred 2px hairline progress bar.
 *
 * <p><b>Zero text during reload:</b> the font atlas is not ready while
 * resources load (text would draw as {@code ▯▯} tofu), so the brand artwork
 * is textures only. Fades out in lockstep with vanilla's
 * {@code fadeOutStart} timing.</p>
 *
 * <p>26.3 names: Yarn {@code SplashOverlay}/{@code progress}/
 * {@code reloadCompleteTime} are {@code LoadingOverlay}/{@code currentProgress}
 * /{@code fadeOutStart}. {@code require = 0} so the game still boots if the
 * overlay internals move.</p>
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {

    private static final Identifier JAYVER_LOGO =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/logo_mark.png");
    private static final Identifier JAYVER_WORDMARK =
            Identifier.fromNamespaceAndPath("jayver", "textures/gui/wordmark.png");

    private static final int LOGO_SIZE = 44;
    private static final int WORDMARK_W = 200;
    private static final int WORDMARK_H = 30; // source 398x60, uniform scale
    private static final int GAP = 10;
    private static final int BAR_GAP = 18;
    private static final int BAR_H = 2;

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

        // Fade timing: < -1 = not fading, 0..1s = holding opaque, > 1s = fading out.
        float fadeOut = this.fadeOutStart > -1L
                ? (net.minecraft.util.Util.getMillis() - this.fadeOutStart) / 1000.0F
                : -1.0F;
        float fade = fadeOut < 0.0F ? 1.0F : (fadeOut <= 1.0F ? 1.0F : Math.max(0.0F, 2.0F - fadeOut));
        if (fade <= 0.01F) {
            return;
        }

        int tint = Theme.withAlphaScale(0xFFFFFFFF, fade);

        // Fully opaque obsidian backdrop while loading.
        context.fill(0, 0, screenWidth, screenHeight, Theme.withAlphaScale(0xFF060709, fade));

        // Brand stack, centred as one block: logo → wordmark → hairline bar.
        int blockHeight = LOGO_SIZE + GAP + WORDMARK_H + BAR_GAP + BAR_H;
        int top = (screenHeight - blockHeight) / 2;
        int centreX = screenWidth / 2;

        context.blit(RenderPipelines.GUI_TEXTURED, JAYVER_LOGO,
                centreX - LOGO_SIZE / 2, top,
                0.0F, 0.0F, LOGO_SIZE, LOGO_SIZE, 256, 256, 256, 256, tint);
        context.blit(RenderPipelines.GUI_TEXTURED, JAYVER_WORDMARK,
                centreX - WORDMARK_W / 2, top + LOGO_SIZE + GAP,
                0.0F, 0.0F, WORDMARK_W, WORDMARK_H, 398, 60, 398, 60, tint);

        // Centred 2px hairline progress bar.
        int barWidth = Math.min(240, (int) (screenWidth * 0.38));
        int barX = centreX - barWidth / 2;
        int barY = top + LOGO_SIZE + GAP + WORDMARK_H + BAR_GAP;
        context.fill(barX, barY, barX + barWidth, barY + BAR_H,
                Theme.withAlphaScale(0xFFFFFFFF, fade * 0.16F));
        float clamped = Math.max(0.0F, Math.min(1.0F, this.currentProgress));
        int fill = (int) Math.floor(clamped * barWidth);
        if (fill > 0) {
            context.fill(barX, barY, barX + fill, barY + BAR_H,
                    Theme.withAlphaScale(0xFFF5F5F5, fade));
        }
    }
}
