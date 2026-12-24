package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.screen.JayverBackgrounds;
import dev.jayver.client.fabric26.screen.JayverTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla rotating panorama and dark dirt menu backgrounds on ALL
 * non-in-world screens and loading/transition screens (Connecting, Receiving
 * Level, World Loading, Generic Message, Progress, Disconnected) with the
 * active Jayver Client background + live native GPU blur + vignette.
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {

    @Shadow
    protected Minecraft minecraft;
    @Shadow
    public int width;
    @Shadow
    public int height;

    @Shadow
    protected abstract void extractBlurredBackground(GuiGraphicsExtractor context);

    @Unique
    private boolean jayver$isLoadingScreen() {
        Object self = this;
        return self instanceof ConnectScreen
                || self instanceof LevelLoadingScreen
                || self instanceof GenericMessageScreen
                || self instanceof ProgressScreen
                || self instanceof DisconnectedScreen;
    }

    @Unique
    private boolean jayver$shouldReplaceBackdrop() {
        if (minecraft == null || ((Object) this) instanceof JayverTitleScreen) {
            return false;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.config().client.customTitleScreen) {
            return false;
        }
        return minecraft.level == null || jayver$isLoadingScreen();
    }

    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$unifiedMenuBackground(GuiGraphicsExtractor context, float delta, CallbackInfo ci) {
        if (!jayver$shouldReplaceBackdrop() || width <= 0 || height <= 0) {
            return;
        }
        Identifier tex = JayverBackgrounds.activeStaticTexture(minecraft);
        int[] sz = JayverBackgrounds.textureSize(minecraft, tex);
        JayverBackgrounds.drawCover(context, tex, sz[0], sz[1], width, height);
        context.nextStratum();
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
        ci.cancel();
    }

    @Inject(
            method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void jayver$softMenuScrim(GuiGraphicsExtractor context, int x, int y, int w, int h, CallbackInfo ci) {
        if (!jayver$shouldReplaceBackdrop()) {
            return;
        }
        // Subtle matte scrim instead of opaque vanilla dirt/dark tiling so the blurred Jayver bg stays visible.
        context.fill(x, y, x + w, y + h, jayver$isLoadingScreen() ? 0x4406070A : 0x5C06070A);
        ci.cancel();
    }
}
