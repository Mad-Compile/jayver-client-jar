package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.screen.JayverBackgrounds;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures world loading / Nether / End transition screens render the active
 * Jayver Client background with live native GPU blur and vignette (Yarn 1.21.11).
 */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin extends Screen {

    protected LevelLoadingScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$loadingBackdrop(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.customTitleScreen || client == null || width <= 0 || height <= 0) {
            return;
        }
        Identifier tex = JayverBackgrounds.activeStaticTexture(client);
        int[] sz = JayverBackgrounds.textureSize(client, tex);
        JayverBackgrounds.drawCover(context, tex, sz[0], sz[1], width, height);
        context.createNewRootLayer();
        if (state.config().client.titleBackgroundBlur) {
            applyBlur(context);
        }
        JayverBackgrounds.drawVignetteAndScrim(context, width, height);
        context.fill(0, 0, width, height, 0x4406070A);
        ci.cancel();
    }
}
