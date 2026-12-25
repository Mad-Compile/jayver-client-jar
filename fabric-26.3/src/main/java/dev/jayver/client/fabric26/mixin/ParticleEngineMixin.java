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
 * Lightweight particle burst & storm optimizer (MC 26.3):
 * <ul>
 *   <li>Skips heavy rain splash particles when {@code reduceRainParticles} is enabled.</li>
 *   <li>Skips distant rain/splash particles (&gt; 48 blocks from camera).</li>
 *   <li>Caps runaway queued particle bursts so dense explosions/lobbies never stall
 *       frame pacing, while preserving critical PvP feedback particles up to a
 *       higher safety ceiling.</li>
 * </ul>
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
        int softCap = state != null ? state.perf().activeParticleCap : JAYVER_SOFT_QUEUE_CAP;
        int hardCap = Math.max(softCap + 512, JAYVER_HARD_QUEUE_CAP);
        int queued = this.particlesToAdd.size();
        if (queued >= hardCap) {
            cir.setReturnValue(null);
            return;
        }

        if (state != null && state.perf().blockBreakParticleCull && type == ParticleTypes.BLOCK) {
            cir.setReturnValue(null);
            return;
        }

        boolean isRain = type == ParticleTypes.RAIN || type == ParticleTypes.SPLASH;
        if (isRain) {
            if (state != null && state.config().client.reduceRainParticles && type == ParticleTypes.RAIN) {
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
                    cir.setReturnValue(null);
                    return;
                }
            }
        }

        boolean combatEssential = jayver$isCombatEssential(type);
        if (!combatEssential) {
            if (queued >= softCap) {
                cir.setReturnValue(null);
                return;
            }
            if (state != null && softCap <= 1000) {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.gameRenderer != null) {
                    Vec3 cam = mc.gameRenderer.mainCamera().position();
                    double dx = x - cam.x;
                    double dy = y - cam.y;
                    double dz = z - cam.z;
                    if (dx * dx + dy * dy + dz * dz > 36.0 * 36.0) {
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
                || type == ParticleTypes.DAMAGE_INDICATOR;
    }
}
