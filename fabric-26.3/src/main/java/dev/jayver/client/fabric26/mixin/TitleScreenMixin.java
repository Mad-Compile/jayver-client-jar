package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.screen.JayverTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps the vanilla title screen for {@link JayverTitleScreen} when
 * {@code customTitleScreen} is enabled (MC 26.3 — {@code net.minecraft.
 * client.gui.screens.TitleScreen}). Requires = 0 so the game still boots if
 * the title screen internals move.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    @Inject(method = "init", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$useCustomTitle(CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        Minecraft client = Minecraft.getInstance();
        if (state == null || !state.config().client.customTitleScreen) {
            return;
        }
        if (client.gui.screen() instanceof JayverTitleScreen) {
            return;
        }
        ci.cancel();
        client.gui.setScreen(new JayverTitleScreen());
    }
}
