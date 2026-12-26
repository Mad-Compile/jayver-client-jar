package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import dev.jayver.client.fabric26.perf.RenderPerfState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;

/**
 * Priority-based particle budget, behind-camera culling (&gt; 6m for non-combat
 * particles), and ambient distance culling (MC 26.3).
 *
 * <p>Always preserves PvP combat feedback: {@code CRIT}, {@code ENCHANTED_HIT},
 * {@code DAMAGE_INDICATOR}, {@code SWEEP_ATTACK}, {@code EXPLOSION},
 * {@code EXPLOSION_EMITTER}, {@code TOTEM_OF_UNDYING}, {@code FLASH}, and
 * potion/effect ({@code ENTITY_EFFECT}) particles.</p>
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Unique private static final double JAYVER_RAIN_CULL_DIST_SQ = 48.0 * 48.0;
    @Unique private static final double JAYVER_BEHIND_CAM_MIN_DIST_SQ = 36.0; // 6 blocks
    @Unique private static final double JAYVER_BEHIND_CAM_DOT = -0.15;
    @Unique private static final int JAYVER_SOFT_QUEUE_CAP = 2048;
    @Unique private static final int JAYVER_HARD_QUEUE_CAP = 4096;

    @Shadow
    @Final
    private Queue<Particle> particlesToAdd;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$optimizeParticles(ParticleOptions options, double x, double y, double z,
                                          double vx, double vy, double vz,
                                          CallbackInfoReturnable<Particle> cir) {
        if (options == null || dev.jayver.client.fabric26.perf.JayverPulse.SAFE_MODE) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        RenderPerfState perf = state != null ? state.perf() : null;
        var type = options.getType();
        boolean combatEssential = jayver$isCombatEssential(type);

        int softCap = perf != null ? perf.activeParticleCap : JAYVER_SOFT_QUEUE_CAP;
        int hardCap = Math.max(softCap + 512, JAYVER_HARD_QUEUE_CAP);
        int queued = this.particlesToAdd.size();
        if (queued >= hardCap) {
            if (perf != null) perf.markParticleCulled();
            cir.setReturnValue(null);
            return;
        }

        if (perf != null && perf.blockBreakParticleCull && type == ParticleTypes.BLOCK) {
            perf.markParticleCulled();
            cir.setReturnValue(null);
            return;
        }

        // Fast behind-camera reject for non-combat particles beyond 6 blocks using cached camera pose.
        if (!combatEssential && perf != null && perf.isBehindCamera(x, y, z, JAYVER_BEHIND_CAM_MIN_DIST_SQ, JAYVER_BEHIND_CAM_DOT)) {
            perf.markParticleCulled();
            cir.setReturnValue(null);
            return;
        }

        boolean isRain = type == ParticleTypes.RAIN || type == ParticleTypes.SPLASH;
        if (isRain) {
            if (state != null && state.config().client.reduceRainParticles && type == ParticleTypes.RAIN) {
                perf.markParticleCulled();
                cir.setReturnValue(null);
                return;
            }
            if (perf != null && perf.hasCamera) {
                double dx = x - perf.camX;
                double dy = y - perf.camY;
                double dz = z - perf.camZ;
                double maxRainSq = perf.fastWeather ? 20.0 * 20.0 : JAYVER_RAIN_CULL_DIST_SQ;
                if (dx * dx + dy * dy + dz * dz > maxRainSq) {
                    perf.markParticleCulled();
                    cir.setReturnValue(null);
                    return;
                }
            }
        }

        if (!combatEssential) {
            if (queued >= softCap) {
                if (perf != null) perf.markParticleCulled();
                cir.setReturnValue(null);
                return;
            }
            if (perf != null && perf.hasCamera && jayver$isAmbient(type)) {
                double dx = x - perf.camX;
                double dy = y - perf.camY;
                double dz = z - perf.camZ;
                if (dx * dx + dy * dy + dz * dz > perf.ambientParticleDistSq) {
                    perf.markParticleCulled();
                    cir.setReturnValue(null);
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
                || type == ParticleTypes.FLASH
                || type == ParticleTypes.ENTITY_EFFECT;
    }

    @Unique
    private static boolean jayver$isAmbient(Object type) {
        return type == ParticleTypes.CAMPFIRE_COSY_SMOKE
                || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE
                || type == ParticleTypes.SMOKE
                || type == ParticleTypes.LARGE_SMOKE
                || type == ParticleTypes.PORTAL
                || type == ParticleTypes.MYCELIUM
                || type == ParticleTypes.ASH
                || type == ParticleTypes.WHITE_ASH
                || type == ParticleTypes.CRIMSON_SPORE
                || type == ParticleTypes.WARPED_SPORE
                || type == ParticleTypes.SPORE_BLOSSOM_AIR
                || type == ParticleTypes.FALLING_SPORE_BLOSSOM
                || type == ParticleTypes.CHERRY_LEAVES
                || type == ParticleTypes.BUBBLE
                || type == ParticleTypes.DRIPPING_WATER
                || type == ParticleTypes.DRIPPING_LAVA
                || type == ParticleTypes.SPLASH;
    }
}
