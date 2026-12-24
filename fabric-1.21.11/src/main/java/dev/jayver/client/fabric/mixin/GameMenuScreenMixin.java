package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.screen.JayverOverlayScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pause Menu entry (Yarn 1.21.11) — adds a quiet top-left "Jayver" button to
 * the pause screen that opens the Right-Shift overlay.
 *
 * <p>{@code require = 0}: optional affordance; the game boots without it if
 * the pause screen layout moves.</p>
 */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {

    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void jayver$addJayverButton(CallbackInfo ci) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Jayver Client"), button ->
                        MinecraftClient.getInstance().setScreen(new JayverOverlayScreen()))
                .dimensions(12, 12, 104, 20)
                .build());
    }
}
