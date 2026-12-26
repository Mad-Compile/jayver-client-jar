package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.OcclusionCuller;
import dev.jayver.client.fabric26.perf.PerfCompat;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Distance fast-reject, loot-safe dropped-item/XP-orb overdraw caps, and async
 * voxel-DDA occlusion culling for entities (MC 26.3).
 *
 * <p>Never culls the local player, entities within 4 blocks, glowing entities,
 * crosshair-targeted entities, projectiles, or bosses ({@link EnderDragon},
 * {@link WitherBoss}). Items and XP orbs within 8 blocks are always rendered.</p>
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private <E extends Entity> void jayver$cullEntity(E entity, Frustum frustum,
                                                      double camX, double camY, double camZ,
                                                      float partialTicks,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (entity == null || !PerfCompat.shouldRunOcclusionCulling()) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state == null) {
            return;
        }
        RenderPerfState perf = state.perf();
        if (!perf.cullEntities) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || entity == mc.player || entity.isCurrentlyGlowing()
                || entity == mc.crosshairPickEntity
                || entity instanceof Projectile
                || entity instanceof EnderDragon
                || entity instanceof WitherBoss) {
            return;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq <= 16.0) {
            return; // 4-block safety bubble.
        }

        boolean isItem = entity instanceof ItemEntity;
        boolean isOrb = entity instanceof ExperienceOrb;

        // Loot-safe overdraw cap beyond 8 blocks (64 sq).
        if (isItem) {
            if (distSq > 64.0) {
                if (distSq > perf.maxItemStandDistSq
                        || perf.renderedItemEntitiesThisFrame >= perf.maxItemEntitiesPerFrame) {
                    perf.markEntityCulled();
                    cir.setReturnValue(false);
                    return;
                }
            }
            if (OcclusionCuller.instance().isEntityOccluded(entity.getId())) {
                perf.markEntityCulled();
                cir.setReturnValue(false);
                return;
            }
            perf.renderedItemEntitiesThisFrame++;
            return;
        }

        if (isOrb) {
            if (distSq > 64.0) {
                if (distSq > perf.maxItemStandDistSq
                        || perf.renderedXpOrbsThisFrame >= perf.maxXpOrbsPerFrame) {
                    perf.markEntityCulled();
                    cir.setReturnValue(false);
                    return;
                }
            }
            if (OcclusionCuller.instance().isEntityOccluded(entity.getId())) {
                perf.markEntityCulled();
                cir.setReturnValue(false);
                return;
            }
            perf.renderedXpOrbsThisFrame++;
            return;
        }

        double maxDistSq;
        if (entity instanceof ArmorStand || entity instanceof ItemFrame) {
            maxDistSq = perf.maxItemStandDistSq;
        } else if (entity instanceof Player) {
            maxDistSq = perf.maxEntityDistSq;
        } else {
            maxDistSq = perf.maxPassiveDistSq;
        }
        if (distSq > maxDistSq) {
            perf.markEntityCulled();
            cir.setReturnValue(false);
            return;
        }

        if (OcclusionCuller.instance().isEntityOccluded(entity.getId())) {
            perf.markEntityCulled();
            cir.setReturnValue(false);
        }
    }
}
