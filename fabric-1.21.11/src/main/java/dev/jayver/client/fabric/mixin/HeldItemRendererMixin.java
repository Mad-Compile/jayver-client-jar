package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Viewmodel Tweak (Yarn 1.21.11): lowers offhand shield and scales/offsets offhand items.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void jayver$pushViewmodel(AbstractClientPlayerEntity player, float tickDelta, float pitch,
                                      Hand hand, float swingProgress, ItemStack item, float equipProgress,
                                      MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                      CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.viewmodelTweakModule().isEnabled() || item.isEmpty()) {
            return;
        }
        matrices.push();
        if (hand == Hand.OFF_HAND) {
            var s = state.viewmodelTweakModule().settings();
            if (item.isOf(Items.SHIELD)) {
                float drop = (s.getInt("lowShield") / 100.0f) * 0.55f;
                matrices.translate(0.0f, -drop, 0.0f);
            } else {
                float scale = (float) s.getDouble("offhandScale");
                float yOff = (float) s.getDouble("offhandYOffset");
                matrices.translate(0.0f, yOff, 0.0f);
                matrices.scale(scale, scale, scale);
            }
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void jayver$popViewmodel(AbstractClientPlayerEntity player, float tickDelta, float pitch,
                                     Hand hand, float swingProgress, ItemStack item, float equipProgress,
                                     MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                     CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || !state.viewmodelTweakModule().isEnabled() || item.isEmpty()) {
            return;
        }
        matrices.pop();
    }
}
