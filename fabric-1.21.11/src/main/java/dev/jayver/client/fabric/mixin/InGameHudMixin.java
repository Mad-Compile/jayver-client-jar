package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Per-frame telemetry sampling (HEAD) and Jayver HUD widget rendering (TAIL)
 * on top of the vanilla in-game HUD.
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void jayver$sampleFrame(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state != null) {
            state.frameTick();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void jayver$renderWidgets(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) {
            return;
        }
        state.renderHud(context, client);
    }
}
