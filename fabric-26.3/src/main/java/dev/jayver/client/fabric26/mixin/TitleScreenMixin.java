package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.screen.JayverTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps the vanilla title screen for {@link JayverTitleScreen} when
 * {@code customTitleScreen} is enabled (MC 26.3). When disabled, adds a
 * compact top-left toggle on the vanilla title screen to re-enable Jayver GUI.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    protected TitleScreenMixin(Component title) {
        super(title);
    }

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

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$addCustomGuiToggle(CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || state.config().client.customTitleScreen) {
            return;
        }
        this.addRenderableWidget(Button.builder(Component.literal("Jayver GUI: OFF"), btn -> {
            state.config().client.customTitleScreen = true;
            state.save();
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.gui.setScreen(new JayverTitleScreen());
            }
        }).bounds(10, 10, 96, 20).build());
    }
}
