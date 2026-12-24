package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.Level;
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

    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$disableEntityShadows(EntityRenderState state, Minecraft minecraft,
                                             Level level, CallbackInfo ci) {
        JayverClientState clientState = JayverClient26Mod.state();
        if (clientState != null && clientState.config().client.disableEntityShadows) {
            ci.cancel();
        }
    }
}
