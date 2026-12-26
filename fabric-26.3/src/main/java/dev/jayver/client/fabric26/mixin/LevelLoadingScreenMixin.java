package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.screen.JayverBackgrounds;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures world loading / Nether / End transition screens render the active
 * Jayver Client background with live native GPU blur and vignette (MC 26.3).
 */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin extends Screen {

    protected LevelLoadingScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$loadingBackdrop(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.config().client.customTitleScreen || minecraft == null || width <= 0 || height <= 0) {
            return;
        }
        Identifier tex = JayverBackgrounds.activeStaticTexture(minecraft);
        int[] sz = JayverBackgrounds.textureSize(minecraft, tex);
        JayverBackgrounds.drawCover(context, tex, sz[0], sz[1], width, height);
        context.nextStratum();
        if (state.config().client.titleBackgroundBlur) {
            extractBlurredBackground(context);
        }
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
        context.fill(0, 0, width, height, 0x4406070A);
        ci.cancel();
    }
}
