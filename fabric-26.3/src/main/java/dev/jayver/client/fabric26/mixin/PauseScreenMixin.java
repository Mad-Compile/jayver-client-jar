package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.screen.JayverOverlayScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pause Menu entry (MC 26.3) — adds a quiet top-left "Jayver" button to the
 * pause screen that opens the Right-Shift overlay.
 *
 * <p>{@code require = 0}: optional affordance; the game boots without it if
 * the pause screen layout moves.</p>
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$addJayverButton(CallbackInfo ci) {
        this.addRenderableWidget(Button.builder(Component.literal("Jayver Client"), button ->
                        Minecraft.getInstance().gui.setScreen(new JayverOverlayScreen()))
                .bounds(12, 12, 104, 20)
                .build());
    }
}
