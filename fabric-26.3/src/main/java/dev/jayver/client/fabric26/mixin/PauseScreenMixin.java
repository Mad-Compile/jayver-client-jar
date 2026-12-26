package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.screen.JayverPauseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the standard Pause Menu with {@link JayverPauseScreen} (MC 26.3)
 * when custom Jayver GUI is enabled. Holding {@code Shift+Esc}, using silent
 * {@code F3+Esc}, or toggling Jayver GUI off falls back cleanly to the vanilla
 * {@link PauseScreen} with a top-left toggle to switch back.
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
        JayverClientState state = JayverClient26Mod.state();
        if (mc == null || !this.showsPauseMenu() || mc.hasShiftDown()) {
            return;
        }
        if (state != null && !state.config().client.customTitleScreen) {
            return;
        }
        mc.gui.setScreen(new JayverPauseScreen());
        ci.cancel();
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$addCustomGuiToggle(CallbackInfo ci) {
        if (!this.showsPauseMenu()) {
            return;
        }
        this.addRenderableWidget(Button.builder(Component.literal("Jayver GUI: OFF"), btn -> {
            JayverClientState state = JayverClient26Mod.state();
            if (state != null) {
                state.config().client.customTitleScreen = true;
                state.save();
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.gui.setScreen(new JayverPauseScreen());
            }
        }).bounds(10, 10, 96, 20).build());
    }
}
