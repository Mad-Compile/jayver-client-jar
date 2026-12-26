package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Viewmodel Tweak (MC 26.3): lowers offhand shield and scales/offsets offhand items.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), require = 0)
    private void jayver$pushViewmodel(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handState,
                                      float partialTicks, float xRot, InteractionHand hand, float attack,
                                      ItemStack item, float equip, PoseStack poseStack,
                                      SubmitNodeCollector collector, int light, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.viewmodelTweakModule().isEnabled() || item.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        if (hand == InteractionHand.OFF_HAND) {
            var s = state.viewmodelTweakModule().settings();
            if (item.is(Items.SHIELD)) {
                float drop = (s.getInt("lowShield") / 100.0f) * 0.55f;
                poseStack.translate(0.0f, -drop, 0.0f);
            } else {
                float scale = (float) s.getDouble("offhandScale");
                float yOff = (float) s.getDouble("offhandYOffset");
                poseStack.translate(0.0f, yOff, 0.0f);
                poseStack.scale(scale, scale, scale);
            }
        }
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"), require = 0)
    private void jayver$popViewmodel(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handState,
                                     float partialTicks, float xRot, InteractionHand hand, float attack,
                                     ItemStack item, float equip, PoseStack poseStack,
                                     SubmitNodeCollector collector, int light, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.viewmodelTweakModule().isEnabled() || item.isEmpty()) {
            return;
        }
        poseStack.popPose();
    }
}
