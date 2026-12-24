package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.screen.JayverTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla rotating daytime panorama on secondary / loading
 * screens (Singleplayer, Multiplayer, Options, Resource Packs, Connecting,
 * World Loading) with cover-cropped {@code jayver:textures/ui/menu_bg.png},
 * letting Minecraft's native menu blur + dark scrim sit seamlessly on top.
 * Never touches {@link JayverTitleScreen} or in-world pause screens.
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {

    @Unique
    private static final Identifier JAYVER_MENU_BG = Identifier.of("jayver", "textures/ui/menu_bg.png");
    @Unique
    private static final int JAYVER_MENU_BG_W = 1024;
    @Unique
    private static final int JAYVER_MENU_BG_H = 576;

    @Shadow
    protected MinecraftClient client;
    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$unifiedMenuBackground(DrawContext context, float delta, CallbackInfo ci) {
        if (client == null || client.world != null) {
            return;
        }
        if (((Object) this) instanceof JayverTitleScreen) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.config().client.customTitleScreen) {
            return;
        }
        if (width <= 0 || height <= 0) {
            return;
        }

        // Cover-crop source UVs so menu_bg.png fills any aspect ratio with zero distortion.
        float srcAspect = (float) JAYVER_MENU_BG_W / JAYVER_MENU_BG_H;
        float dstAspect = (float) width / height;
        float u = 0.0F;
        float v = 0.0F;
        int regionW = JAYVER_MENU_BG_W;
        int regionH = JAYVER_MENU_BG_H;
        if (srcAspect > dstAspect) {
            regionW = Math.max(1, Math.round(JAYVER_MENU_BG_H * dstAspect));
            u = (JAYVER_MENU_BG_W - regionW) * 0.5F;
        } else if (srcAspect < dstAspect) {
            regionH = Math.max(1, Math.round(JAYVER_MENU_BG_W / dstAspect));
            v = (JAYVER_MENU_BG_H - regionH) * 0.5F;
        }

        context.drawTexture(RenderPipelines.GUI_TEXTURED, JAYVER_MENU_BG,
                0, 0, u, v, width, height,
                regionW, regionH, JAYVER_MENU_BG_W, JAYVER_MENU_BG_H, 0xFFFFFFFF);
        context.createNewRootLayer();
        ci.cancel();
    }
}
