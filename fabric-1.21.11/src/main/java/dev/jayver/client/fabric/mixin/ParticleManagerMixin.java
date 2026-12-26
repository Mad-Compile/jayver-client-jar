package dev.jayver.client.fabric.mixin;

import dev.jayver.client.fabric.JayverClientMod;
import dev.jayver.client.fabric.JayverClientState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips heavy rain splash particles during storms when
 * {@code reduceRainParticles} is enabled.
 */
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {

    @Inject(
            method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void jayver$skipRainSplashes(ParticleEffect parameters, double x, double y, double z,
                                         double velocityX, double velocityY, double velocityZ,
                                         CallbackInfoReturnable<Particle> cir) {
        if (parameters == null || parameters.getType() != ParticleTypes.RAIN) {
            return;
        }
        JayverClientState state = JayverClientMod.state();
        if (state != null && state.config().client.reduceRainParticles) {
            cir.setReturnValue(null);
        }
    }
}
