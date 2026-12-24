package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.screen.JayverBackgrounds;
import dev.jayver.client.fabric.screen.JayverTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla rotating panorama and dark dirt menu backgrounds on ALL
 * non-in-world screens and loading/transition screens (Yarn 1.21.11).
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {

    @Shadow
    protected MinecraftClient client;
    @Shadow
    public int width;
    @Shadow
    public int height;

    @Unique
    private boolean jayver$isLoadingScreen() {
        Object self = this;
        return self instanceof ConnectScreen
                || self instanceof LevelLoadingScreen
                || self instanceof MessageScreen
                || self instanceof ProgressScreen
                || self instanceof DisconnectedScreen;
    }

    @Unique
    private boolean jayver$shouldReplaceBackdrop() {
        if (client == null || ((Object) this) instanceof JayverTitleScreen) {
            return false;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.customTitleScreen) {
            return false;
        }
        return client.world == null || jayver$isLoadingScreen();
    }

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$unifiedMenuBackground(DrawContext context, float delta, CallbackInfo ci) {
        if (!jayver$shouldReplaceBackdrop() || width <= 0 || height <= 0) {
            return;
        }
        Identifier tex = JayverBackgrounds.activeStaticTexture(client);
        int[] sz = JayverBackgrounds.textureSize(client, tex);
        JayverBackgrounds.drawCover(context, tex, sz[0], sz[1], width, height);
        context.createNewRootLayer();
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
        ci.cancel();
    }

    @Inject(
            method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void jayver$softMenuScrim(DrawContext context, int x, int y, int w, int h, CallbackInfo ci) {
        if (!jayver$shouldReplaceBackdrop()) {
            return;
        }
        context.fill(x, y, x + w, y + h, jayver$isLoadingScreen() ? 0x4406070A : 0x5C06070A);
        ci.cancel();
    }
}
