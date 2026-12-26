package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;

/**
 * Priority-based particle budget, ambient distance culling, and storm/debris
 * optimizer (MC 26.3). Always preserves PvP combat feedback particles.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Unique private static final double JAYVER_RAIN_CULL_DIST_SQ = 48.0 * 48.0;
    @Unique private static final int JAYVER_SOFT_QUEUE_CAP = 2048;
    @Unique private static final int JAYVER_HARD_QUEUE_CAP = 4096;

    @Shadow
    @Final
    private Queue<Particle> particlesToAdd;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$optimizeParticles(ParticleOptions options, double x, double y, double z,
                                          double vx, double vy, double vz,
                                          CallbackInfoReturnable<Particle> cir) {
        if (options == null) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        var type = options.getType();
        boolean combatEssential = jayver$isCombatEssential(type);

        int softCap = state != null ? state.perf().activeParticleCap : JAYVER_SOFT_QUEUE_CAP;
        int hardCap = Math.max(softCap + 512, JAYVER_HARD_QUEUE_CAP);
        int queued = this.particlesToAdd.size();
        if (queued >= hardCap) {
            if (state != null) state.perf().markParticleCulled();
            cir.setReturnValue(null);
            return;
        }

        if (state != null && state.perf().blockBreakParticleCull && type == ParticleTypes.BLOCK) {
            state.perf().markParticleCulled();
            cir.setReturnValue(null);
            return;
        }

        boolean isRain = type == ParticleTypes.RAIN || type == ParticleTypes.SPLASH;
        if (isRain) {
            if (state != null && state.config().client.reduceRainParticles && type == ParticleTypes.RAIN) {
                state.perf().markParticleCulled();
                cir.setReturnValue(null);
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.gameRenderer != null) {
                Vec3 cam = mc.gameRenderer.mainCamera().position();
                double dx = x - cam.x;
                double dy = y - cam.y;
                double dz = z - cam.z;
                if (dx * dx + dy * dy + dz * dz > JAYVER_RAIN_CULL_DIST_SQ) {
                    if (state != null) state.perf().markParticleCulled();
                    cir.setReturnValue(null);
                    return;
                }
            }
        }

        if (!combatEssential) {
            if (queued >= softCap) {
                if (state != null) state.perf().markParticleCulled();
                cir.setReturnValue(null);
                return;
            }
            if (state != null && jayver$isAmbient(type)) {
                double maxDistSq = state.perf().ambientParticleDistSq;
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.gameRenderer != null) {
                    Vec3 cam = mc.gameRenderer.mainCamera().position();
                    double dx = x - cam.x;
                    double dy = y - cam.y;
                    double dz = z - cam.z;
                    if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                        state.perf().markParticleCulled();
                        cir.setReturnValue(null);
                    }
                }
            }
        }
    }

    @Unique
    private static boolean jayver$isCombatEssential(Object type) {
        return type == ParticleTypes.CRIT
                || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.TOTEM_OF_UNDYING
                || type == ParticleTypes.SWEEP_ATTACK
                || type == ParticleTypes.DAMAGE_INDICATOR
                || type == ParticleTypes.EXPLOSION
                || type == ParticleTypes.EXPLOSION_EMITTER
                || type == ParticleTypes.FLASH;
    }

    @Unique
    private static boolean jayver$isAmbient(Object type) {
        return type == ParticleTypes.CAMPFIRE_COSY_SMOKE
                || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE
                || type == ParticleTypes.SMOKE
                || type == ParticleTypes.LARGE_SMOKE
                || type == ParticleTypes.MYCELIUM
                || type == ParticleTypes.ASH
                || type == ParticleTypes.WHITE_ASH
                || type == ParticleTypes.CRIMSON_SPORE
                || type == ParticleTypes.WARPED_SPORE
                || type == ParticleTypes.SPORE_BLOSSOM_AIR
                || type == ParticleTypes.FALLING_SPORE_BLOSSOM
                || type == ParticleTypes.CHERRY_LEAVES
                || type == ParticleTypes.ENTITY_EFFECT
                || type == ParticleTypes.BUBBLE
                || type == ParticleTypes.DRIPPING_WATER
                || type == ParticleTypes.DRIPPING_LAVA;
    }
}
