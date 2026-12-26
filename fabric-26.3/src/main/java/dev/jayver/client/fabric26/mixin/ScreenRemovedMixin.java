package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.screen.ServerPreviewWidget;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures screens owning a {@link ServerPreviewWidget} cleanly dispose sockets
 * and favicon GPU textures on {@link Screen#removed()}.
 */
@Mixin(Screen.class)
public abstract class ScreenRemovedMixin {

    @Inject(method = "removed", at = @At("TAIL"), require = 0)
    private void jayver$closeServerPreview(CallbackInfo ci) {
        if (this instanceof ServerPreviewWidget.Owner owner) {
            owner.jayver$closePreview();
        }
    }
}
