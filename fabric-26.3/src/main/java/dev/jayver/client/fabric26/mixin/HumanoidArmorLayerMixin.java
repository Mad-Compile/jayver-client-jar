package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Strips armor layer vertex submissions on distant humanoid entities beyond
 * {@code maxLayerDistSq} (never within 20 blocks).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<S extends HumanoidRenderState> {

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cullDistantArmor(PoseStack poseStack, SubmitNodeCollector collector,
                                         int packedLight, S renderState,
                                         float yRot, float xRot, CallbackInfo ci) {
        if (renderState == null) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.distantLayerCull) {
            return;
        }
        if (renderState.distanceToCameraSq > 400.0 && renderState.distanceToCameraSq > perf.maxLayerDistSq) {
            ci.cancel();
        }
    }
}
