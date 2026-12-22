package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import dev.jayver.client.fabric.screen.JayverTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps vanilla's title screen for Jayver's when the setting is on.
 * {@code require = 0}: purely optional visual hook, vanilla stays usable.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    @Inject(method = "init", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$useCustomTitle(CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        MinecraftClient client = MinecraftClient.getInstance();
        if (state == null || !state.config().client.customTitleScreen) {
            return;
        }
        if (client.currentScreen instanceof JayverTitleScreen) {
            return;
        }
        ci.cancel();
        client.setScreen(new JayverTitleScreen());
    }
}
