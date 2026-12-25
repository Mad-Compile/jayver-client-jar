package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Low Fire (MC 26.3) — lowers the first-person fire overlay by the configured
 * percentage and optionally hides it while Fire Resistance is active.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {

    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$lowFire(PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                       TextureAtlasSprite sprite, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.lowFireModule().isEnabled()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (state.lowFireModule().hideWithFireRes()
                && client.player != null
                && client.player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            ci.cancel();
            return;
        }
        int offset = state.lowFireModule().offsetPercent();
        if (offset >= 100) {
            ci.cancel();
            return;
        }
        poseStack.translate(0.0f, -0.55f * (offset / 100.0f), 0.0f);
    }

    @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true, require = 0)
    private static void jayver$hideUnderwater(
            net.minecraft.client.renderer.state.level.PlayerRenderState.WaterOverlay overlay,
            PoseStack poseStack, SubmitNodeCollector collector, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.cleanScreenModule().hideUnderwater()) {
            ci.cancel();
        }
    }
}
