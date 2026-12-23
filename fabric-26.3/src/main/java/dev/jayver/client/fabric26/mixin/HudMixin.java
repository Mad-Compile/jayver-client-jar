package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In-game HUD hook (MC 26.3). Yarn {@code InGameHud}/{@code Gui} render is
 * {@code net.minecraft.client.gui.Hud#extractRenderState(GuiGraphicsExtractor,
 * DeltaTracker)} — in 26.3 {@code net.minecraft.client.gui.Gui} became the
 * screen manager, so the HUD lives on {@code Hud}.
 *
 * <p>HEAD samples one frame of telemetry; TAIL renders the six Jayver glass
 * pills while the player exists and the HUD is not hidden.</p>
 */
@Mixin(Hud.class)
public abstract class HudMixin {

    // Public accessor (not the private field) — verified on real 26.3: both
    // mcopt and SkaffyAPI shadow isHidden() this way.
    @Shadow
    public abstract boolean isHidden();

    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void jayver$sampleFrame(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null) {
            state.frameTick();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void jayver$renderWidgets(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        // Equivalent of the old !options.hudHidden guard — 26.3 keeps the
        // flag on Hud itself (toggled by Hud#toggle / F1).
        if (client.player == null || this.isHidden()) {
            return;
        }
        state.renderHud(graphics, client);
    }
}
