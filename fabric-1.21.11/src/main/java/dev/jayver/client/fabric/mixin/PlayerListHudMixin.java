package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.Theme;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tab Ping QoL (Yarn 1.21.11) — replaces the 5-bar icon with exact color-coded
 * numeric latency ({@code 42ms}).
 */
@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {

    @Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$numericPing(DrawContext context, int width, int x, int y,
                                    PlayerListEntry entry, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.chatTabQolModule().tabNumericPing() || entry == null) {
            return;
        }
        int ms = Math.max(0, entry.getLatency());
        int color = ms < 60 ? 0xFF4ADE80 : (ms < 140 ? 0xFFFBBF24 : 0xFFF87171);
        String text = ms + "ms";
        TextRenderer font = Theme.textRenderer();
        context.drawText(font, text, x + width - font.getWidth(text) - 1, y, color, true);
        ci.cancel();
    }
}
