package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips entity ground shadow decals (all in Ultra FPS / legacy toggle; items,
 * XP orbs, and distant entities &gt; 16 blocks in Competitive) and culls distant
 * world-space entity nametags (always preserving crosshair target).
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {

    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$disableEntityShadows(EntityRenderState state, Minecraft minecraft,
                                             Level level, CallbackInfo ci) {
        JayverClientState clientState = JayverClient26Mod.state();
        if (clientState == null) {
            return;
        }
        RenderPerfState perf = clientState.perf();
        if (perf.shadowCullAll) {
            ci.cancel();
            return;
        }
        if (perf.disableEntityShadows && state != null) {
            if (state.entityType == EntityTypes.ITEM
                    || state.entityType == EntityTypes.EXPERIENCE_ORB
                    || state.distanceToCameraSq > perf.maxShadowDistSq) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$cullDistantNametag(T entity, double distanceToCameraSq,
                                           CallbackInfoReturnable<Boolean> cir) {
        JayverClientState clientState = JayverClient26Mod.state();
        if (clientState == null) {
            return;
        }
        RenderPerfState perf = clientState.perf();
        if (!perf.distantNametagCull || distanceToCameraSq <= perf.maxNametagDistSq) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && entity == mc.crosshairPickEntity) {
            return;
        }
        cir.setReturnValue(false);
    }

    @Inject(
            method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
            at = @At("TAIL"),
            require = 0
    )
    private void jayver$decorateNametag(T entity, EntityRenderState renderState, float partialTick,
                                        double maxDist, double scoreDist, CallbackInfo ci) {
        if (renderState == null || renderState.nameTag == null
                || !(entity instanceof net.minecraft.world.entity.player.Player player)) {
            return;
        }
        JayverClientState clientState = JayverClient26Mod.state();
        if (clientState == null) {
            return;
        }
        renderState.nameTag = dev.jayver.client.fabric26.nametags.JayverUserCache.decoratePlayerNametag(
                Minecraft.getInstance(), player, renderState.nameTag, clientState.nametagsModule());
    }
}
