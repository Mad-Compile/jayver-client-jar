package dev.jayver.client.fabric26.mixin;

import dev.jayver.client.fabric26.JayverClient26Mod;
import dev.jayver.client.fabric26.JayverClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pushes atmospheric/terrain haze out when {@code disableTerrainFog} is
 * enabled. Never touches Blindness, Darkness, Water, Lava, or Powder Snow fog.
 */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class AtmosphericFogEnvironmentMixin {

    private static final float NO_FOG_DISTANCE = 1_000_000.0F;

    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private void jayver$disableTerrainFog(FogData data, Camera camera, ClientLevel level,
                                          float viewDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        JayverClientState state = JayverClient26Mod.state();
        if (state == null || !state.config().client.disableTerrainFog) {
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
    }
}
