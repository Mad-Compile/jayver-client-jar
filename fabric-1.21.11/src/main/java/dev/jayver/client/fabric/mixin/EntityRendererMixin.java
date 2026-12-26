package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips entity ground shadow decals when {@code disableEntityShadows} is
 * enabled to improve performance in crowded lobbies.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(
            method = "updateShadow(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/world/World;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void jayver$disableEntityShadows(EntityRenderState state, MinecraftClient client,
                                             World world, CallbackInfo ci) {
        JayverClientState clientState = JayverClientMod.state();
        if (clientState != null && clientState.config().client.disableEntityShadows) {
            ci.cancel();
        }
    }
}
