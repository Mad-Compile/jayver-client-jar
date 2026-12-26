package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.Theme;
import dev.jayver.client.fabric26.nametags.JayverUserCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tab Ping QoL and Jayver Nametags badge (MC 26.3): replaces the 5-bar icon
 * with exact color-coded numeric latency ({@code 42ms}) and prepends the Jayver
 * badge glyph beside confirmed Jayver users.
 */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true, require = 0)
    private void jayver$tabBadge(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || info == null) {
            return;
        }
        Component base = cir.getReturnValue();
        Component decorated = JayverUserCache.decorateTabName(info, base, state.nametagsModule());
        if (decorated != base) {
            cir.setReturnValue(decorated);
        }
    }

    @Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$numericPing(GuiGraphicsExtractor graphics, int width, int x, int y,
                                    PlayerInfo info, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.chatTabQolModule().tabNumericPing() || info == null) {
            return;
        }
        int ms = Math.max(0, info.getLatency());
        int color = ms < 60 ? 0xFF4ADE80 : (ms < 140 ? 0xFFFBBF24 : 0xFFF87171);
        String text = ms + "ms";
        Font font = Theme.textRenderer();
        graphics.text(font, text, x + width - font.width(text) - 1, y, color, true);
        ci.cancel();
    }
}
