package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clears 3D underwater fog when Clean Screen's underwater toggle is enabled,
 * keeping sky/water tint intact and never overriding Blindness or Darkness.
 */
@Mixin(WaterFogEnvironment.class)
public abstract class WaterFogEnvironmentMixin {

    private static final float NO_FOG_DISTANCE = 1_000_000.0F;

    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private void jayver$clearUnderwaterFog(FogData data, Camera camera, ClientLevel level,
                                           float viewDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.cleanScreenModule().hideUnderwater()) {
            return;
        }
        if (camera != null && camera.entity() instanceof LivingEntity living) {
            if (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)) {
                return;
            }
        }
        data.environmentalStart = NO_FOG_DISTANCE;
        data.environmentalEnd = NO_FOG_DISTANCE;
        data.renderDistanceStart = NO_FOG_DISTANCE;
        data.renderDistanceEnd = NO_FOG_DISTANCE;
        data.skyEnd = NO_FOG_DISTANCE;
        data.cloudEnd = NO_FOG_DISTANCE;
    }
}
