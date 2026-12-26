package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Low Fire (Yarn 1.21.11) — lowers the first-person fire overlay by the
 * configured percentage and optionally hides it while Fire Resistance is active.
 */
@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {

    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$lowFire(MatrixStack matrices, VertexConsumerProvider vertices,
                                       Sprite sprite, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.lowFireModule().isEnabled()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (state.lowFireModule().hideWithFireRes()
                && client.player != null
                && client.player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            ci.cancel();
            return;
        }
        int offset = state.lowFireModule().offsetPercent();
        if (offset >= 100) {
            ci.cancel();
            return;
        }
        matrices.translate(0.0f, -0.55f * (offset / 100.0f), 0.0f);
    }
}
