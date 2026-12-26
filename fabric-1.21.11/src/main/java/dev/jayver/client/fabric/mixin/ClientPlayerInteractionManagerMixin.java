package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purely observational attack hook (Yarn 1.21.11): feeds Combo Counter, Reach
 * Display, Target HUD, and optional Particle Multiplier crit sparks.
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {

    @Inject(method = "attackEntity", at = @At("HEAD"), require = 0)
    private void jayver$onAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        JayverClientState state = JayverClientMod.state();
        if (state == null || player == null || target == null) {
            return;
        }
        Vec3d eye = player.getCameraPosVec(1.0f);
        Vec3d clamped = new Vec3d(
                Math.max(target.getBoundingBox().minX, Math.min(eye.x, target.getBoundingBox().maxX)),
                Math.max(target.getBoundingBox().minY, Math.min(eye.y, target.getBoundingBox().maxY)),
                Math.max(target.getBoundingBox().minZ, Math.min(eye.z, target.getBoundingBox().maxZ)));
        double dist = eye.distanceTo(clamped);
        state.combat().onAttack(target.getId(), dist, System.currentTimeMillis());

        if (state.particleMultiplierModule().isEnabled() && target instanceof LivingEntity) {
            int extra = state.particleMultiplierModule().multiplier() - 1;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.particleManager != null) {
                if (state.particleMultiplierModule().alwaysCritSparks()) {
                    for (int i = 0; i < Math.max(1, extra); i++) {
                        mc.particleManager.addEmitter(target, ParticleTypes.CRIT);
                    }
                } else if (extra > 0 && player.fallDistance > 0.0f && !player.isOnGround()) {
                    for (int i = 0; i < extra; i++) {
                        mc.particleManager.addEmitter(target, ParticleTypes.CRIT);
                    }
                }
            }
        }
    }
}
