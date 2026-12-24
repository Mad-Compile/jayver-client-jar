package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips heavy rain splash particles during storms when
 * {@code reduceRainParticles} is enabled.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void jayver$skipRainSplashes(ParticleOptions options, double x, double y, double z,
                                         double vx, double vy, double vz,
                                         CallbackInfoReturnable<Particle> cir) {
        if (options == null || options.getType() != ParticleTypes.RAIN) {
            return;
        }
        JayverClientState state = JayverClient26Mod.state();
        if (state != null && state.config().client.reduceRainParticles) {
            cir.setReturnValue(null);
        }
    }
}
