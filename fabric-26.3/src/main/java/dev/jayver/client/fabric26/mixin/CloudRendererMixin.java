package dev.jayver.client.fabric26.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fast clouds/sky toggle: skips heavy cloud passes when {@code fastSkyClouds} is active.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$fastClouds(CloudStatus status, RenderPass pass, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.perf().fastSkyClouds) {
            ci.cancel();
        }
    }

    @Inject(method = "renderOit", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$fastCloudsOit(CloudStatus status, OitStage stage,
                                      GpuTextureView view, OitRenderPassProvider.Parameters params,
                                      CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.perf().fastSkyClouds) {
            ci.cancel();
        }
    }
}
