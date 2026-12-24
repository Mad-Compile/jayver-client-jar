package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purely observational attack hook (MC 26.3): feeds Combo Counter, Reach
 * Display, Target HUD, and optional Particle Multiplier crit/sharpness sparks.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Inject(method = "attack", at = @At("HEAD"), require = 0)
    private void jayver$onAttack(Player player, Entity target, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || player == null || target == null) {
            return;
        }
        Vec3 eye = player.getEyePosition(1.0f);
        Vec3 clamped = new Vec3(
                Math.max(target.getBoundingBox().minX, Math.min(eye.x, target.getBoundingBox().maxX)),
                Math.max(target.getBoundingBox().minY, Math.min(eye.y, target.getBoundingBox().maxY)),
                Math.max(target.getBoundingBox().minZ, Math.min(eye.z, target.getBoundingBox().maxZ)));
        double dist = eye.distanceTo(clamped);
        state.combat().onAttack(target.getId(), dist, System.currentTimeMillis());

        if (state.particleMultiplierModule().isEnabled() && target instanceof LivingEntity) {
            int extra = state.particleMultiplierModule().multiplier() - 1;
            Minecraft mc = Minecraft.getInstance();
            if (mc.particleEngine != null) {
                if (state.particleMultiplierModule().alwaysCritSparks()) {
                    for (int i = 0; i < Math.max(1, extra); i++) {
                        mc.particleEngine.createTrackingEmitter(target, ParticleTypes.CRIT);
                    }
                } else if (extra > 0 && player.fallDistance > 0.0f && !player.onGround()) {
                    for (int i = 0; i < extra; i++) {
                        mc.particleEngine.createTrackingEmitter(target, ParticleTypes.CRIT);
                    }
                }
            }
        }
    }
}
