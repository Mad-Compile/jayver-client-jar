package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.screen.JayverPauseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the standard Pause Menu with {@link JayverPauseScreen} (MC 26.3).
 * Holding {@code Shift+Esc} or using silent {@code F3+Esc} falls back cleanly
 * to the vanilla {@link PauseScreen}.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    @Shadow
    public abstract boolean showsPauseMenu();

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$openCustomPauseScreen(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !this.showsPauseMenu() || mc.hasShiftDown()) {
            return;
        }
        mc.gui.setScreen(new JayverPauseScreen());
        ci.cancel();
    }
}
