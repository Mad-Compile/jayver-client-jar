package dev.jayver.client.fabric26.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Strips cape layer rendering on distant players beyond {@code maxLayerDistSq}
 * (never local player, never within 20 blocks).
 */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cullDistantCape(PoseStack poseStack, SubmitNodeCollector collector,
                                        int packedLight, AvatarRenderState renderState,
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
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null && renderState.id == mc.player.getId()) {
            return;
        }
        if (renderState.distanceToCameraSq > 400.0 && renderState.distanceToCameraSq > perf.maxLayerDistSq) {
            ci.cancel();
        }
    }
}
